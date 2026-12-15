package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.builtin.bientity.RelativeRotationCondition.Axis;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.Expression;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Optional;

public final class VelocityCondition implements ConditionType<EntityCtx, VelocityCondition.Cfg> {
    public record Cfg(Optional<Expression> x, Optional<Expression> y, Optional<Expression> z, List<Axis> axes,
                      Comparison comparison, Expression compareTo) {
        boolean perAxis() {
            return x.isPresent() || y.isPresent() || z.isPresent();
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("x", Expression.DOUBLE_OR_EXPR).forGetter(Cfg::x),
            LoggedOptionalField.strict("y", Expression.DOUBLE_OR_EXPR).forGetter(Cfg::y),
            LoggedOptionalField.strict("z", Expression.DOUBLE_OR_EXPR).forGetter(Cfg::z),
            LoggedOptionalField.strict("axes", SingleOrList.of(Axis.CODEC))
                .xmap(axes -> axes.orElse(List.of()), axes -> axes.isEmpty() ? Optional.empty() : Optional.of(axes))
                .forGetter(Cfg::axes),
            Comparison.CODEC.optionalFieldOf("comparison", Comparison.GREATER_EQUAL).forGetter(Cfg::comparison),
            Expression.DOUBLE_OR_EXPR.optionalFieldOf("compare_to", Expression.constant(0)).forGetter(Cfg::compareTo)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        double[] movement = MovingCondition.movement(entity);
        double x = movement[0];
        double y = movement[1];
        double z = movement[2];
        if (cfg.perAxis()) {
            return passes(cfg, cfg.x, x, entity) && passes(cfg, cfg.y, y, entity) && passes(cfg, cfg.z, z, entity);
        }
        List<Axis> axes = cfg.axes;
        double value = axes.isEmpty() ? Math.sqrt(x * x + y * y + z * z) : 0.0;
        for (int i = 0; i < axes.size(); i++) {
            value += switch (axes.get(i)) {
                case X -> x;
                case Y -> y;
                case Z -> z;
            };
        }
        return cfg.comparison.compare(value, cfg.compareTo.eval(entity));
    }

    private static boolean passes(Cfg cfg, Optional<Expression> compareTo, double value, Entity entity) {
        return compareTo.isEmpty() || cfg.comparison.compare(value, compareTo.get().eval(entity));
    }
}
