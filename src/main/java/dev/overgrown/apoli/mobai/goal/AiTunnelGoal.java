package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.MobPathingPower;
import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.PlayerWork;
import dev.overgrown.apoli.mobai.RouteBlocks;
import dev.overgrown.apoli.mobai.route.RouteGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/**
 * Digs a straight tunnel the way the player faces when it starts: {@code length} blocks long, {@code width} wide and
 * {@code height} tall, filling holes in the floor when apoli:mob_pathing allows placing. Stops at liquids, blocks it can't
 * break, or holes it can't fill.
 */
public final class AiTunnelGoal extends PlayerTaskGoal {
    private final int length, width, height;
    private BlockPos origin;
    private Direction dir;
    private int step = 1;
    private boolean finished;
    private RouteGoal stand;
    private int standStep = -1;

    public AiTunnelGoal(PlayerPilot pilot, int length, int width, int height, double speed) {
        super(pilot, speed);
        this.length = Math.max(1, length);
        this.width = Mth.clamp(width, 1, 5);
        this.height = Mth.clamp(height, 2, 5);
    }

    @Override
    public boolean canUse() {
        return !finished && player() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        ServerPlayer p = player();
        if (origin == null && p != null) {
            origin = new BlockPos(Mth.floor(p.getX()), Mth.floor(p.getY() + 0.5D), Mth.floor(p.getZ()));
            dir = p.getDirection();
        }
    }

    private BlockPos center(int i) {
        return origin.relative(dir, i);
    }

    private List<BlockPos> cells(int i) {
        List<BlockPos> list = new ArrayList<>();
        Direction right = dir.getClockWise();
        for (int h = height - 1; h >= 0; h--) {
            for (int w = -(width - 1) / 2; w <= width / 2; w++) list.add(center(i).relative(right, w).above(h));
        }
        return list;
    }

    private static boolean liquidNear(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) if (!level.getFluidState(pos.relative(d)).isEmpty()) return true;
        return !level.getFluidState(pos).isEmpty();
    }

    @Override
    public void tick() {
        ServerPlayer p = player();
        if (p == null || origin == null) return;
        if (step > length) {
            finished = true;
            halt();
            return;
        }
        ServerLevel level = p.serverLevel();
        for (BlockPos cell : cells(step)) {
            if (RouteBlocks.open(level, cell) && level.getFluidState(cell).isEmpty()) continue;
            if (liquidNear(level, cell)) {
                finished = true;
                return;
            }
            if (!workable(p, cell)) {
                standAt(step - 1);
                return;
            }
            halt();
            lookAt(cell);
            if (PlayerWork.breakBlock(p, cell) == PlayerWork.Result.FAILED) finished = true;
            return;
        }
        BlockPos floor = center(step).below();
        if (!RouteBlocks.solid(level, floor)) {
            MobPathingPower.Config cfg = MobPathingPower.config(pilot);
            if (cfg == null || !cfg.allowPlace()) {
                finished = true;
                return;
            }
            List<Item> items = cfg.throwaway();
            lookAt(floor);
            PlayerWork.Result r = PlayerWork.place(p, floor, center(step - 1).below(), st -> items.contains(st.getItem()) && st.getItem() instanceof BlockItem);
            if (r == PlayerWork.Result.FAR) standAt(step - 1);
            else if (r == PlayerWork.Result.FAILED) finished = true;
            return;
        }
        step++;
    }

    private void standAt(int i) {
        if (standStep != i) {
            standStep = i;
            BlockPos c = center(Math.max(0, i));
            stand = RouteGoal.exact(c.getX(), c.getY(), c.getZ());
        }
        go(stand, center(Math.max(0, i)));
    }
}
