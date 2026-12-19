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
        if (!(entity instanceof ServerPlayer) || !(entity instanceof KnownMovement known) || entity.isPassenger()) {
            return entity.getDeltaMovement();
        }
        if (entity.level().getGameTime() - known.apoli$knownMovementTime() > STALE_TICKS) return Vec3.ZERO;
        return new Vec3(known.apoli$knownX(), known.apoli$knownY(), known.apoli$knownZ());
    }

    public static double observed(Entity entity, Direction.Axis axis) {
        if (entity.level().isClientSide()) return onClient(entity, axis);
        if (entity instanceof ServerPlayer && entity instanceof KnownMovement known && !entity.isPassenger()) {
            if (entity.level().getGameTime() - known.apoli$knownMovementTime() > STALE_TICKS) return 0.0;
            return axis.choose(known.apoli$knownX(), known.apoli$knownY(), known.apoli$knownZ());
        }
        return entity.getDeltaMovement().get(axis);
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
