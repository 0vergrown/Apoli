package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerNavigation;
import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.route.RouteGoal;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/** Keeps travelling toward chunks the player hasn't been in, preferring to carry on the way they were going. */
public final class AiExploreGoal extends PlayerTaskGoal {
    private final int distance;
    private final LongOpenHashSet visited = new LongOpenHashSet();
    private BlockPos dest;
    private RouteGoal goal;
    private long since;
    private float heading = Float.NaN;

    public AiExploreGoal(PlayerPilot pilot, int distance, double speed) {
        super(pilot, speed);
        this.distance = Math.max(16, distance);
    }

    @Override
    public boolean canUse() {
        return player() != null;
    }

    @Override
    public void start() {
        dest = null;
    }

    @Override
    public void tick() {
        ServerPlayer p = player();
        if (p == null) return;
        visited.add(p.chunkPosition().toLong());
        if (visited.size() > 65536) visited.clear();
        PlayerNavigation nav = nav();
        int fx = Mth.floor(p.getX()), fy = Mth.floor(p.getY() + 0.5D), fz = Mth.floor(p.getZ());
        boolean failed = nav != null && nav.failedAt() >= since && nav.route() == null;
        if (dest == null || goal.isEnd(fx, fy, fz) || failed || now() - since > 1200) pick(p, failed);
        go(goal, dest);
    }

    private void pick(ServerPlayer p, boolean failed) {
        if (Float.isNaN(heading) || failed) heading = p.getYRot() + (failed ? 90.0F + p.getRandom().nextFloat() * 180.0F : 0.0F);
        float best = heading;
        double bestScore = -Double.MAX_VALUE;
        for (int k = 0; k < 12; k++) {
            float yaw = heading + k * 30.0F;
            double rx = -Math.sin(yaw * Mth.DEG_TO_RAD), rz = Math.cos(yaw * Mth.DEG_TO_RAD);
            int fresh = 0;
            for (int d = 16; d <= distance; d += 16) {
                long c = ChunkPos.asLong(Mth.floor(p.getX() + rx * d) >> 4, Mth.floor(p.getZ() + rz * d) >> 4);
                if (!visited.contains(c)) fresh++;
            }
            double turn = Math.abs(Mth.wrapDegrees(yaw - heading)) / 180.0D;
            double score = fresh - turn * 2.0D + p.getRandom().nextDouble() * 0.5D;
            if (score > bestScore) {
                bestScore = score;
                best = yaw;
            }
        }
        heading = best;
        double rx = -Math.sin(best * Mth.DEG_TO_RAD), rz = Math.cos(best * Mth.DEG_TO_RAD);
        int x = Mth.floor(p.getX() + rx * distance), z = Mth.floor(p.getZ() + rz * distance);
        dest = new BlockPos(x, p.getBlockY(), z);
        goal = RouteGoal.column(x, z, 6.0D);
        since = now();
    }
}
