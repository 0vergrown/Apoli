package dev.overgrown.apoli.util;

import dev.overgrown.apoli.access.KnownMovement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class KnownMotion {
    private static final long STALE_TICKS = 2;

    private KnownMotion() {}

    public static Vec3 of(Entity entity) {
        if (!(entity instanceof ServerPlayer player)) return entity.getDeltaMovement();
        if (!player.isPassenger() && player instanceof KnownMovement known
            && player.level().getGameTime() - known.apoli$knownMovementTime() > STALE_TICKS) {
            return Vec3.ZERO;
        }
        return player.getKnownMovement();
    }
}
