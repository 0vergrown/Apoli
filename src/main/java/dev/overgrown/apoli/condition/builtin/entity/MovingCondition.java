package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.util.KnownMotion;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;

public final class MovingCondition implements ConditionType<EntityCtx, MovingCondition.Cfg> {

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
        double[] out = MOVEMENT[entity.level().isClientSide() ? 1 : 0];
        out[0] = KnownMotion.observed(entity, Direction.Axis.X);
        out[1] = KnownMotion.observed(entity, Direction.Axis.Y);
        out[2] = KnownMotion.observed(entity, Direction.Axis.Z);
        return out;
    }
}
