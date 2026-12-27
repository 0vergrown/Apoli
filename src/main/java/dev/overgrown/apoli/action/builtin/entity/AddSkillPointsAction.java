package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.skill.SkillData;
import dev.overgrown.apoli.skill.SkillDataAttachment;
import dev.overgrown.apoli.skill.SkillPoints;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class AddSkillPointsAction implements ActionType<EntityCtx, AddSkillPointsAction.Cfg> {
    public record Cfg(ResourceLocation skillTree, Optional<Expression> points) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.fieldOf("skill_tree").forGetter(Cfg::skillTree),
            LoggedOptionalField.strict("points", Expression.INT_OR_EXPR).forGetter(Cfg::points)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        SkillData data = SkillDataAttachment.get(player);
        int points = cfg.points.isPresent()
            ? SkillPoints.amountOf(cfg.points.get(), player, data.getPoints(cfg.skillTree))
            : 1;
        if (points == 0) return;
        data.addPoints(cfg.skillTree, points);
        ApoliNetwork.sendSkillState(player);
    }
}
