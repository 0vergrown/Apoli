package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.MobPathingPower;
import dev.overgrown.apoli.mobai.PlayerNavigation;
import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.RouteBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import dev.overgrown.apoli.mobai.route.RouteGoal;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;

/** A goal only a player's stand-in runs: it walks the player along routes and has them work blocks with their hands. */
abstract class PlayerTaskGoal extends Goal {
    final PlayerPilot pilot;
    final double speed;

    PlayerTaskGoal(PlayerPilot pilot, double speed) {
        this.pilot = pilot;
        this.speed = speed;
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Nullable
    ServerPlayer player() {
        ServerPlayer p = pilot.player();
        return p != null && p.isAlive() && !p.isSpectator() ? p : null;
    }

    @Nullable
    PlayerNavigation nav() {
        return pilot.getNavigation() instanceof PlayerNavigation n ? n : null;
    }

    long now() {
        return pilot.level().getGameTime();
    }

    boolean allowBreak() {
        MobPathingPower.Config cfg = MobPathingPower.config(pilot);
        return cfg != null && cfg.allowBreak();
    }

    boolean allowPlace() {
        MobPathingPower.Config cfg = MobPathingPower.config(pilot);
        return cfg != null && cfg.allowPlace();
    }

    void lookAt(BlockPos pos) {
        pilot.getLookControl().setLookAt(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 180.0F, 90.0F);
    }

    void lookAt(Vec3 at) {
        pilot.getLookControl().setLookAt(at.x, at.y, at.z, 180.0F, 90.0F);
    }

    /** Heads along a route to the goal, unless already following one there. */
    void go(RouteGoal goal, BlockPos target) {
        PlayerNavigation nav = nav();
        if (nav == null) return;
        PlayerNavigation.RoutePath r = nav.route();
        if (r != null && r.leadsTo(goal)) return;
        nav.moveTo(goal, target, speed);
    }

    void halt() {
        PlayerNavigation nav = nav();
        if (nav != null && nav.route() != null) nav.stop();
    }

    /** Within reach, and a face of the block can be seen from the eyes (or it is right beside the player). */
    static boolean workable(ServerPlayer p, BlockPos pos) {
        if (!dev.overgrown.apoli.mobai.PlayerWork.canReach(p, pos, 0.0D)) return false;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) return true;
        BlockPos feet = p.blockPosition();
        return pos.distManhattan(feet) <= 1 || pos.distManhattan(feet.above()) <= 1;
    }

    /** Some side of the block is open to stand at or see. */
    static boolean exposed(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) if (RouteBlocks.open(level, pos.relative(d))) return true;
        return false;
    }

    /** The nearest item lying within {@code range} of a point that the player has room for and the filter allows. */
    @Nullable
    static ItemEntity nearestItem(ServerPlayer p, Vec3 around, double range, Predicate<ItemEntity> filter) {
        List<ItemEntity> items = p.level().getEntitiesOfClass(ItemEntity.class,
            new net.minecraft.world.phys.AABB(around, around).inflate(range), e -> e.isAlive() && !e.getItem().isEmpty());
        ItemEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ItemEntity e : items) {
            if (!room(p, e) || !filter.test(e)) continue;
            double d = e.distanceToSqr(p);
            if (d < bestD) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    static boolean room(ServerPlayer p, ItemEntity e) {
        var inv = p.getInventory();
        return inv.getFreeSlot() >= 0 || inv.getSlotWithRemainingSpace(e.getItem()) >= 0;
    }

    private int fetching = -1;
    private RouteGoal fetchGoal;
    private BlockPos fetchAt;

    /** Walks onto an item so it is picked up. */
    void fetch(ItemEntity item) {
        BlockPos at = item.blockPosition();
        if (item.getId() != fetching || !at.equals(fetchAt)) {
            fetching = item.getId();
            fetchAt = at;
            fetchGoal = RouteGoal.near(item.getX(), Math.floor(item.getY() + 0.2D), item.getZ(), 0.9D);
        }
        go(fetchGoal, at);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        halt();
    }
}
