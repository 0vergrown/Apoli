package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.skill.SkillTrees;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class BuySkillAction implements ActionType<EntityCtx, BuySkillAction.Cfg> {
    public record Cfg(ResourceLocation skill, Optional<Expression> cost) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.fieldOf("skill").forGetter(Cfg::skill),
            LoggedOptionalField.strict("cost", Expression.INT_OR_EXPR).forGetter(Cfg::cost)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        if (SkillTrees.tryPurchase(player, cfg.skill, cfg.cost.orElse(null))) ApoliNetwork.sendSkillState(player);
    }
}
