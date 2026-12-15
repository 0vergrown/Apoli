package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.fire.FireTypes;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

public final class SetOnFireAction implements ActionType<EntityCtx, SetOnFireAction.Cfg> {
    public record Cfg(Expression duration, Optional<ResourceLocation> fireType) {}

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Expression.INT_OR_EXPR.fieldOf("duration").forGetter(Cfg::duration),
        LoggedOptionalField.strict("fire_type", IdCodecs.ID).forGetter(Cfg::fireType)
    ).apply(i, Cfg::new));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        FireTypes.ignite(entity, cfg.duration.evalInt(entity), cfg.fireType.orElse(null));
    }
}
