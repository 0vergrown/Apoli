package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.entity.Rotations;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

public final class ModifyRotationAction implements ActionType<EntityCtx, ModifyRotationAction.Cfg> {
    public record Cfg(Optional<Expression> yaw, Optional<Expression> pitch, boolean relative) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("yaw", Expression.FLOAT_OR_EXPR).forGetter(Cfg::yaw),
            LoggedOptionalField.of("pitch", Expression.FLOAT_OR_EXPR).forGetter(Cfg::pitch),
            Codec.BOOL.optionalFieldOf("relative", false).forGetter(Cfg::relative)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (entity.level().isClientSide()) return;
        Rotations.modify(entity, evaluate(cfg.yaw, entity), evaluate(cfg.pitch, entity), cfg.relative);
    }

    private static Float evaluate(Optional<Expression> angle, Entity entity) {
        if (angle.isEmpty()) return null;
        float degrees = (float) angle.get().eval(entity);
        return Float.isFinite(degrees) ? degrees : null;
    }
}
