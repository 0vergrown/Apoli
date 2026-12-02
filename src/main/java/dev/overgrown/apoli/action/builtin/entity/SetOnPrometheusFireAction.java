package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import it.crystalnest.prometheus.api.FireManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

public class SetOnPrometheusFireAction implements ActionType<EntityCtx, SetOnPrometheusFireAction.Cfg> {
    public record Cfg(Expression duration, Optional<ResourceLocation> fireType) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec((i) -> i.group(
                        Expression.INT_OR_EXPR.fieldOf("duration").forGetter(SetOnPrometheusFireAction.Cfg::duration),
                        ResourceLocation.CODEC.optionalFieldOf("fire_type").forGetter(SetOnPrometheusFireAction.Cfg::fireType))
                .apply(i, SetOnPrometheusFireAction.Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx entityCtx) {
        Entity entity = entityCtx.entity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        int seconds = cfg.duration.evalInt(entity);

        if (cfg.fireType.isPresent()) {
            FireManager.setOnFire(entity, seconds, cfg.fireType.get());
        } else {
            entity.igniteForSeconds(seconds);
        }
    }
}