package dev.overgrown.apoli.mobai;

import dev.overgrown.apoli.mobai.route.Route;
import dev.overgrown.apoli.mobai.route.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Block work a driven player does with their own hands, on the server: breaking with the best tool they carry (taking
 * as long as they would), placing blocks from their inventory, and opening doors and gates.
 */
public final class PlayerWork {
    private PlayerWork() {}

    public enum Result { DONE, WORKING, FAR, FAILED }

    private static final class Hands {
        BlockPos breaking;
        float progress;
        int stage = -1;
        long touched = -1000L;
        long busy = -1000L;
        long placed = -1000L;
        long opened = -1000L;
    }

    private static final Map<UUID, Hands> HANDS = new HashMap<>();

    private static Hands hands(ServerPlayer p) {
        return HANDS.computeIfAbsent(p.getUUID(), u -> new Hands());
    }

    static void forget(UUID id) {
        HANDS.remove(id);
    }

    static void clear() {
        HANDS.clear();
    }

    /** Whether the block is within the player's reach (plus {@code extra} blocks), measured from the eyes to its nearest point. */
    public static boolean canReach(net.minecraft.world.entity.player.Player p, BlockPos pos, double extra) {
        Vec3 eye = p.getEyePosition();
        double dx = Math.max(Math.max(pos.getX() - eye.x, eye.x - (pos.getX() + 1)), 0.0D);
        double dy = Math.max(Math.max(pos.getY() - eye.y, eye.y - (pos.getY() + 1)), 0.0D);
        double dz = Math.max(Math.max(pos.getZ() - eye.z, eye.z - (pos.getZ() + 1)), 0.0D);
        double range = (p.getAbilities().instabuild ? 5.0D : 4.5D) + extra;
        return dx * dx + dy * dy + dz * dz < range * range;
    }

    /** Breaking or placing something this tick or the last. */
    public static boolean busy(ServerPlayer p) {
        Hands h = HANDS.get(p.getUUID());
        return h != null && p.level().getGameTime() - h.busy <= 1;
    }

    private static int crackId(ServerPlayer p) {
        return -1 - p.getId();
    }

    /** One tick of breaking the block; DONE once it is gone. */
    public static Result breakBlock(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return Result.DONE;
        if (!canReach(p, pos, 1.0D)) return Result.FAR;
        if (state.getDestroySpeed(level, pos) < 0.0F || !p.mayBuild() || p.blockActionRestricted(level, pos, p.gameMode.getGameModeForPlayer())) {
            return Result.FAILED;
        }
        Hands h = hands(p);
        long now = level.getGameTime();
        h.touched = now;
        h.busy = now;
        if (!pos.equals(h.breaking)) {
            stopBreaking(p, h);
            h.breaking = pos.immutable();
            h.progress = 0.0F;
            h.stage = -1;
            select(p, PlayerRouteWorld.bestTool(p, state));
        }
        h.progress += p.getAbilities().instabuild ? 1.0F : state.getDestroyProgress(p, level, pos);
        if (now % 4 == 0 || h.progress >= 1.0F) p.swing(InteractionHand.MAIN_HAND, true);
        if (h.progress >= 1.0F) {
            stopBreaking(p, h);
            p.gameMode.destroyBlock(pos);
            return level.getBlockState(pos) == state ? Result.FAILED : Result.DONE;
        }
        int stage = (int) (h.progress * 10.0F);
        if (stage != h.stage) {
            h.stage = stage;
            level.destroyBlockProgress(crackId(p), pos, stage);
        }
        return Result.WORKING;
    }

    private static void stopBreaking(ServerPlayer p, Hands h) {
        if (h.breaking != null) {
            p.serverLevel().destroyBlockProgress(crackId(p), h.breaking, -1);
            h.breaking = null;
        }
        h.progress = 0.0F;
        h.stage = -1;
    }

    /** Places one of these items at {@code at}, against {@code against} (or any solid neighbour). */
    public static Result place(ServerPlayer p, BlockPos at, @Nullable BlockPos against, Predicate<ItemStack> items) {
        ServerLevel level = p.serverLevel();
        if (RouteBlocks.solid(level, at)) return Result.DONE;
        if (!canReach(p, at, 1.0D)) return Result.FAR;
        Hands h = hands(p);
        long now = level.getGameTime();
        h.busy = now;
        if (now - h.placed < 4) return Result.WORKING;
        // Wait for the player to be clear of the spot (jumping up to pillar).
        if (p.getBoundingBox().intersects(new AABB(at))) return Result.WORKING;
        int slot = find(p, items);
        if (slot < 0) return Result.FAILED;
        select(p, slot);
        BlockPos support = against != null && RouteBlocks.solid(level, against) ? against : null;
        if (support == null) {
            for (Direction d : Direction.values()) {
                BlockPos n = at.relative(d);
                if (RouteBlocks.solid(level, n)) {
                    support = n;
                    break;
                }
            }
        }
        if (support == null) return Result.FAILED;
        Direction face = PlayerRouteWorld.toward(support, at);
        Vec3 hitAt = Vec3.atCenterOf(support).add(face.getStepX() * 0.5D, face.getStepY() * 0.5D, face.getStepZ() * 0.5D);
        BlockHitResult hit = new BlockHitResult(hitAt, face, support, false);
        ItemStack stack = p.getMainHandItem();
        InteractionResult r = stack.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
        h.placed = now;
        if (r.consumesAction()) {
            p.swing(InteractionHand.MAIN_HAND, true);
            return RouteBlocks.solid(level, at) || !level.getBlockState(at).canBeReplaced() ? Result.DONE : Result.WORKING;
        }
        return Result.FAILED;
    }

    /** Uses an item on the top of a block (seeds on farmland). */
    public static Result useOnTop(ServerPlayer p, BlockPos on, Predicate<ItemStack> items) {
        ServerLevel level = p.serverLevel();
        if (!canReach(p, on, 1.0D)) return Result.FAR;
        Hands h = hands(p);
        long now = level.getGameTime();
        h.busy = now;
        if (now - h.placed < 4) return Result.WORKING;
        int slot = find(p, items);
        if (slot < 0) return Result.FAILED;
        select(p, slot);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5D, 0), Direction.UP, on, false);
        InteractionResult r = p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
        h.placed = now;
        if (r.consumesAction()) {
            p.swing(InteractionHand.MAIN_HAND, true);
            return Result.DONE;
        }
        return Result.FAILED;
    }

    /** Opens a shut door or gate by hand. */
    public static Result open(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!RouteBlocks.shutDoor(state)) return Result.DONE;
        if (!canReach(p, pos, 1.0D)) return Result.FAR;
        Hands h = hands(p);
        long now = level.getGameTime();
        h.busy = now;
        if (now - h.opened < 10) return Result.WORKING;
        h.opened = now;
        Vec3 eye = p.getEyePosition();
        Direction face = Direction.getNearest(eye.x - pos.getX() - 0.5D, 0, eye.z - pos.getZ() - 0.5D);
        state.use(level, p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
        p.swing(InteractionHand.MAIN_HAND, true);
        return RouteBlocks.shutDoor(level.getBlockState(pos)) ? Result.WORKING : Result.DONE;
    }

    /** Does whatever the current route step needs done to the world before the player can make the move. */
    static void forRoute(ServerPlayer p, PlayerNavigation.RoutePath rp, List<Item> throwaway) {
        Step s = rp.step();
        if (s == null) return;
        ServerLevel level = p.serverLevel();
        for (long b : s.breaks) {
            BlockPos pos = BlockPos.of(b);
            if (!RouteBlocks.open(level, pos)) {
                breakBlock(p, pos);
                return;
            }
        }
        Route r = rp.route;
        int i = rp.index();
        int sy = r.fromY(i);
        int low = Math.min(sy, s.y);
        for (int y = low; y <= Math.max(sy, s.y) + 1; y++) {
            BlockPos c = new BlockPos(s.x, y, s.z);
            if (RouteBlocks.shutDoor(level.getBlockState(c))) {
                open(p, c);
                return;
            }
        }
        if (s.place != Step.NONE) {
            BlockPos at = BlockPos.of(s.place);
            if (RouteBlocks.solid(level, at)) return;
            if (s.kind == Step.PILLAR && p.getY() < at.getY() + 1.0D) return;
            BlockPos against = s.against == Step.NONE ? null : BlockPos.of(s.against);
            place(p, at, against, st -> throwaway.contains(st.getItem()) && st.getItem() instanceof BlockItem);
        }
    }

    /** Drops a break that wasn't kept up this tick. */
    static void endTick(ServerPlayer p) {
        Hands h = HANDS.get(p.getUUID());
        if (h != null && h.breaking != null && h.touched < p.level().getGameTime()) stopBreaking(p, h);
    }

    private static int find(ServerPlayer p, Predicate<ItemStack> items) {
        Inventory inv = p.getInventory();
        if (items.test(inv.getItem(inv.selected))) return inv.selected;
        for (int i = 0; i < 36; i++) {
            if (items.test(inv.getItem(i))) return i;
        }
        return -1;
    }

    /** Holds the item in this inventory slot: picks it on the hotbar, or swaps it into the held slot. */
    static void select(ServerPlayer p, int slot) {
        if (slot < 0) return;
        Inventory inv = p.getInventory();
        if (slot >= Inventory.getSelectionSize()) {
            ItemStack from = inv.getItem(slot);
            inv.setItem(slot, inv.getItem(inv.selected));
            inv.setItem(inv.selected, from);
            p.inventoryMenu.broadcastChanges();
            return;
        }
        if (inv.selected != slot) {
            inv.selected = slot;
            if (p.connection != null) p.connection.send(new ClientboundSetCarriedItemPacket(slot));
        }
    }
}
