package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.access.KnownMovement;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class MovingCondition implements ConditionType<EntityCtx, MovingCondition.Cfg> {
    private static final long STALE_TICKS = 2;

    public record Cfg(boolean horizontally, boolean vertically) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("horizontally", true).forGetter(Cfg::horizontally),
            Codec.BOOL.optionalFieldOf("vertically", true).forGetter(Cfg::vertically)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        double[] movement = movement(ctx.raw());
        double dx = movement[0];
        double dy = movement[1];
        double dz = movement[2];
        boolean h = dx * dx + dz * dz > 1.0e-6;
        boolean ve = Math.abs(dy) > 1.0e-3;
        return (cfg.horizontally && h) || (cfg.vertically && ve);
    }

    private static final double[][] MOVEMENT = new double[2][3];

    static double[] movement(Entity entity) {
        boolean client = entity.level().isClientSide();
        double[] out = MOVEMENT[client ? 1 : 0];
        if (client && !entity.isControlledByLocalInstance()) {
            out[0] = entity.getX() - entity.xo;
            out[1] = entity.getY() - entity.yo;
            out[2] = entity.getZ() - entity.zo;
            return out;
        }
        if (entity instanceof ServerPlayer && entity instanceof KnownMovement known && !entity.isPassenger()) {
            boolean fresh = entity.level().getGameTime() - known.apoli$knownMovementTime() <= STALE_TICKS;
            out[0] = fresh ? known.apoli$knownX() : 0.0;
            out[1] = fresh ? known.apoli$knownY() : 0.0;
            out[2] = fresh ? known.apoli$knownZ() : 0.0;
            return out;
        }
        Vec3 v = entity.getDeltaMovement();
        out[0] = v.x;
        out[1] = v.y;
        out[2] = v.z;
        return out;
    }
}
