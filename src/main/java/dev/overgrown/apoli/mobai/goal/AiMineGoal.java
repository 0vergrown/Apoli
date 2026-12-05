package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerNavigation;
import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.PlayerWork;
import dev.overgrown.apoli.mobai.route.RouteGoal;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.context.BlockCtx;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Finds the nearest matching block, walks (and, when apoli:mob_pathing allows, digs and builds) to where it can be reached,
 * breaks it with the best tool the player carries, and picks up what drops. Stops after {@code amount} blocks (0: never).
 */
public class AiMineGoal extends PlayerTaskGoal {
    private final Predicate<BlockState> states;
    private final Optional<BlockCondition> condition;
    private final int range, amount;
    private final boolean collect;
    private final BlockScanner scanner;
    private final Long2LongOpenHashMap skipUntil = new Long2LongOpenHashMap();
    private long nextScan;
    private BlockPos target;
    private RouteGoal targetGoal;
    private long targetSince;
    private int mined;
    private Vec3 dropsAt;
    private long collectUntil;

    public AiMineGoal(PlayerPilot pilot, Predicate<BlockState> states, Optional<BlockCondition> condition, int range, int amount,
                       boolean collect, double speed) {
        super(pilot, speed);
        this.states = states;
        this.condition = condition;
        this.range = range;
        this.amount = amount;
        this.collect = collect;
        this.scanner = new BlockScanner(states, (pos, state) -> passes(pos, state) && fits(pos, state), range);
    }

    private boolean passes(BlockPos pos, BlockState state) {
        if (condition.isEmpty()) return true;
        try {
            return condition.get().test(new BlockCtx(pos.immutable(), state, pilot.level(), pilot.player(), null));
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Whether the block here is still one to take. */
    boolean wanted(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return states.test(state) && passes(pos, state) && fits(pos, state);
    }

    /** More checks a block has to pass, for goals that build on this one. */
    boolean fits(BlockPos pos, BlockState state) {
        return true;
    }

    /** One tick of work on the block: breaking it, here. */
    PlayerWork.Result act(ServerPlayer p, BlockPos pos) {
        return PlayerWork.breakBlock(p, pos);
    }

    /** Called once the work on a block is done: the farm goal replants here. */
    void done(ServerPlayer p, BlockPos pos, BlockState was) {
    }

    @Override
    public boolean canUse() {
        ServerPlayer p = player();
        if (p == null || (amount > 0 && mined >= amount)) return false;
        return collecting() || pick(p) != null;
    }

    @Override
    public boolean canContinueToUse() {
        ServerPlayer p = player();
        if (p == null) return false;
        return target != null || collecting() || (amount <= 0 || mined < amount) && pick(p) != null;
    }

    private boolean collecting() {
        return dropsAt != null && now() < collectUntil;
    }

    private BlockPos pick(ServerPlayer p) {
        if (target != null) return target;
        ServerLevel level = p.serverLevel();
        long now = now();
        if (!scanner.running() && now >= nextScan) scanner.start(level, p.blockPosition());
        if (scanner.running()) {
            if (!scanner.tick(12)) return null;
            nextScan = now + 100;
        }
        boolean dig = allowBreak();
        for (BlockPos pos : scanner.results()) {
            long key = pos.asLong();
            if (skipUntil.get(key) > now) continue;
            if (!wanted(level, pos)) continue;
            if (!dig && !exposed(level, pos)) continue;
            target = pos;
            targetGoal = RouteGoal.reach(pos.getX(), pos.getY(), pos.getZ());
            targetSince = now;
            return pos;
        }
        // Nothing left in the last scan: look again soon.
        if (now + 20 < nextScan) nextScan = now + 20;
        return null;
    }

    private void skip(BlockPos pos) {
        skipUntil.put(pos.asLong(), now() + 600);
        if (skipUntil.size() > 512) skipUntil.clear();
        target = null;
    }

    @Override
    public void tick() {
        ServerPlayer p = player();
        if (p == null) return;
        ServerLevel level = p.serverLevel();
        if (target == null && collecting()) {
            ItemEntity item = nearestItem(p, dropsAt, 6.0D, e -> true);
            if (item == null) {
                dropsAt = null;
                halt();
            } else {
                fetch(item);
            }
            return;
        }
        if (target == null && pick(p) == null) return;
        if (!wanted(level, target)) {
            target = null;
            return;
        }
        PlayerNavigation nav = nav();
        boolean arrived = nav == null || nav.route() == null;
        if (workable(p, target) && (arrived || PlayerWork.canReach(p, target, -1.0D))) {
            halt();
            lookAt(target);
            BlockState was = level.getBlockState(target);
            PlayerWork.Result r = act(p, target);
            if (r == PlayerWork.Result.DONE) {
                mined++;
                done(p, target, was);
                if (collect) {
                    dropsAt = Vec3.atCenterOf(target);
                    collectUntil = now() + 80;
                }
                target = null;
            } else if (r == PlayerWork.Result.FAILED) {
                skip(target);
            }
            return;
        }
        go(targetGoal, target);
        if (nav != null && nav.failedAt() >= targetSince) skip(target);
        else if (now() - targetSince > 1200) skip(target);
    }

    @Override
    public void stop() {
        super.stop();
        target = null;
        dropsAt = null;
    }
}
