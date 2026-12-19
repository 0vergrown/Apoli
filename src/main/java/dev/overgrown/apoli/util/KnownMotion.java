package dev.overgrown.apoli.util;

import dev.overgrown.apoli.access.KnownMovement;
import net.minecraft.core.Direction;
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

    public static double observed(Entity entity, Direction.Axis axis) {
        if (entity.level().isClientSide()) return onClient(entity, axis);
        if (!entity.isPassenger() && entity instanceof KnownMovement known
            && entity.level().getGameTime() - known.apoli$knownMovementTime() > STALE_TICKS) {
            return 0.0;
        }
        return entity.getKnownMovement().get(axis);
    }

    public static double velocity(Entity entity, Direction.Axis axis) {
        return entity.level().isClientSide() ? onClient(entity, axis) : entity.getDeltaMovement().get(axis);
    }

    private static double onClient(Entity entity, Direction.Axis axis) {
        return entity.isControlledByLocalInstance()
            ? entity.getDeltaMovement().get(axis)
            : axis.choose(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
    }
}
