package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerNavigation;
import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.route.RouteGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/** Travels to a place, by whatever route the player can take. Ends on arrival; gives up a while when there is no way. */
public final class AiGotoGoal extends PlayerTaskGoal {
    private final RouteGoal goal;
    private final BlockPos at;
    private long since, retryAt;

    public AiGotoGoal(PlayerPilot pilot, double x, double y, double z, double range, double speed) {
        super(pilot, speed);
        this.goal = RouteGoal.near(x, Math.floor(y), z, Math.max(0.5D, range));
        this.at = BlockPos.containing(x, y, z);
    }

    private boolean arrived(ServerPlayer p) {
        return goal.isEnd(Mth.floor(p.getX()), Mth.floor(p.getY() + 0.5D), Mth.floor(p.getZ()));
    }

    @Override
    public boolean canUse() {
        ServerPlayer p = player();
        return p != null && now() >= retryAt && !arrived(p);
    }

    @Override
    public boolean canContinueToUse() {
        ServerPlayer p = player();
        return p != null && !arrived(p) && now() >= retryAt;
    }

    @Override
    public void start() {
        since = now();
    }

    @Override
    public void tick() {
        go(goal, at);
        PlayerNavigation nav = nav();
        if (nav != null && nav.failedAt() >= since && nav.route() == null) retryAt = now() + 100;
    }
}
