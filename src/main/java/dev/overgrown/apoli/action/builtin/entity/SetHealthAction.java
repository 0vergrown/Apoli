package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class SetHealthAction implements ActionType<EntityCtx, SetHealthAction.Cfg> {
    public record Cfg(Expression health) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec((i) -> i.group(
                        Expression.INT_OR_EXPR.fieldOf("health").forGetter(SetHealthAction.Cfg::health))
                .apply(i, SetHealthAction.Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx entityCtx) {
        Entity entity = entityCtx.entity();

        if (entity instanceof LivingEntity livingEntity) {
            livingEntity.setHealth(cfg.health.evalInt(livingEntity));
        }
    }
}