package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import net.minecraft.world.entity.LivingEntity;

public final class SetHealthAction implements ActionType<EntityCtx, SetHealthAction.Cfg> {
    public record Cfg(Expression health) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            Expression.FLOAT_OR_EXPR.fieldOf("health").forGetter(Cfg::health)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        LivingEntity living = ctx.living();
        if (living == null || living.isDeadOrDying()) return;
        HealAction.setHealth(living, (float) cfg.health.eval(living));
    }
}
