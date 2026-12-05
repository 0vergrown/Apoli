package dev.overgrown.apoli.mobai;

import dev.overgrown.apoli.mobai.route.RouteWorld;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.context.BlockCtx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/** Answers the route finder from a server level, for one player: their tools, and their apoli:mob_pathing rules. */
final class PlayerRouteWorld implements RouteWorld {
    private final ServerLevel level;
    private final ServerPlayer player;
    private final ResolvedPath rules;
    private final Optional<BlockCondition> neverBreak;
    private final Map<BlockState, Integer> stateFlags = new IdentityHashMap<>();
    private final Map<BlockState, Float> breakTimes = new IdentityHashMap<>();
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    /** Block positions that may be broken even though they normally wouldn't (a goal's own target). */
    long allowBreak = Long.MIN_VALUE;

    PlayerRouteWorld(ServerPlayer player, ResolvedPath rules, Optional<BlockCondition> neverBreak) {
        this.level = player.serverLevel();
        this.player = player;
        this.rules = rules;
        this.neverBreak = neverBreak;
    }

    private BlockState state(int x, int y, int z) {
        if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) return null;
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return null;
        return chunk.getBlockState(pos.set(x, y, z));
    }

    @Override
    public int flags(int x, int y, int z) {
        BlockState state = state(x, y, z);
        if (state == null) return UNKNOWN;
        Integer cached = stateFlags.get(state);
        int f;
        if (cached != null) {
            f = cached;
        } else {
            f = classify(state, pos.set(x, y, z));
            stateFlags.put(state, f);
        }
        if (rules != null && rules.hasBlockRules()) {
            if (rules.isBlocked(x, y, z)) f = (f & ~(PASS | OPENABLE | FLOOR | REPLACEABLE)) | TALL;
            else if ((f & FLOOR) != 0 && rules.config.walkable().isPresent() && !rules.isWalkableFloor(x, y + 1, z)) f &= ~FLOOR;
        }
        return f;
    }

    private int classify(BlockState state, BlockPos at) {
        int f = 0;
        FluidState fluid = state.getFluidState();
        if (fluid.is(FluidTags.WATER)) f |= WATER;
        if (fluid.is(FluidTags.LAVA)) f |= LAVA | DANGER;
        VoxelShape shape = state.getCollisionShape(level, at);
        if (shape.isEmpty()) {
            f |= PASS;
        } else {
            AABB box = shape.bounds();
            if (box.maxY <= 0.1875D) f |= PASS;
            else if (box.maxY > 1.0D) f |= TALL;
            else if (box.getXsize() >= 0.5D && box.getZsize() >= 0.5D) f |= FLOOR;
        }
        if (state.is(BlockTags.CLIMBABLE)) f |= CLIMB | PASS;
        Block b = state.getBlock();
        if (state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) || b == Blocks.MAGMA_BLOCK || b == Blocks.CACTUS
            || b == Blocks.SWEET_BERRY_BUSH || b == Blocks.WITHER_ROSE || b == Blocks.POWDER_SNOW || b == Blocks.COBWEB
            || b == Blocks.POINTED_DRIPSTONE || b == Blocks.LAVA_CAULDRON) f |= DANGER;
        if (b instanceof FallingBlock) f |= FALLS;
        if (state.canBeReplaced()) f |= REPLACEABLE;
        if ((b instanceof DoorBlock door && door.type().canOpenByHand()) || b instanceof FenceGateBlock) f = (f & ~(TALL | FLOOR)) | OPENABLE;
        return f;
    }

    @Override
    public float breakTicks(int x, int y, int z) {
        BlockState state = state(x, y, z);
        if (state == null || state.isAir() || (state.hasBlockEntity() && key(x, y, z) != allowBreak)) return -1.0F;
        if (rules != null && rules.isBlocked(x, y, z)) return -1.0F;
        if (neverBreak.isPresent() && key(x, y, z) != allowBreak) {
            try {
                BlockPos p = new BlockPos(x, y, z);
                if (neverBreak.get().test(new BlockCtx(p, state, level, player, null))) return -1.0F;
            } catch (RuntimeException ignored) {
            }
        }
        Float cached = breakTimes.get(state);
        if (cached != null) return cached;
        float t = ticksToBreak(player, state, state.getDestroySpeed(level, pos.set(x, y, z)));
        breakTimes.put(state, t);
        return t;
    }

    private static long key(int x, int y, int z) {
        return BlockPos.asLong(x, y, z);
    }

    /** Ticks to break a block of this hardness with the best tool the player carries; negative when unbreakable. */
    static float ticksToBreak(ServerPlayer player, BlockState state, float hardness) {
        if (hardness < 0.0F) return -1.0F;
        if (hardness == 0.0F || player.getAbilities().instabuild) return 1.0F;
        float best = 1.0F / hardness / (state.requiresCorrectToolForDrops() ? 100.0F : 30.0F);
        var inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            float speed = stack.getDestroySpeed(state);
            boolean right = !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state);
            float progress = speed / hardness / (right ? 30.0F : 100.0F);
            if (progress > best) best = progress;
        }
        return (float) Math.ceil(1.0F / best);
    }

    /** The inventory slot (0-35) holding the best tool for this block, or -1 when bare hands are as good. */
    static int bestTool(ServerPlayer player, BlockState state) {
        var inv = player.getInventory();
        int best = -1;
        float bestScore = 1.0F;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            float speed = stack.getDestroySpeed(state);
            boolean right = !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state);
            float score = speed * (right ? 1.0F : 0.3F);
            if (score > bestScore || (score == bestScore && i == inv.selected)) {
                best = i;
                bestScore = score;
            }
        }
        return best;
    }

    @Override
    public float penalty(int x, int y, int z) {
        if (rules == null || !rules.hasBlockRules()) return 0.0F;
        if (rules.isBlocked(x, y, z)) return -1.0F;
        return rules.avoidPenalty(x, y, z);
    }

    static Direction toward(BlockPos from, BlockPos to) {
        Direction d = Direction.fromDelta(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ());
        return d == null ? Direction.UP : d;
    }
}
