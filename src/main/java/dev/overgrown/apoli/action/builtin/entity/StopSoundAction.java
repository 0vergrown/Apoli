package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.network.payload.StopSoundS2C;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class StopSoundAction implements ActionType<EntityCtx, StopSoundAction.Cfg> {
    public record Cfg(Optional<List<ResourceLocation>> sounds, Optional<PlaySoundAction.Category> category,
                      Expression fadeOut, boolean selfOnly) {}

    @Override
    public MapCodec<Cfg> codec() {
        return AliasingMapCodec.wrap(RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
            LoggedOptionalField.strict("sound", SingleOrList.of(IdCodecs.ID)).forGetter(Cfg::sounds),
            LoggedOptionalField.strict("category", PlaySoundAction.Category.CODEC).forGetter(Cfg::category),
            LoggedOptionalField.of("fade_out", Expression.INT_OR_EXPR, Expression.constant(0)).forGetter(Cfg::fadeOut),
            Codec.BOOL.optionalFieldOf("self_only", false).forGetter(Cfg::selfOnly)
        ).apply(i, Cfg::new)), Map.of("sounds", "sound", "fadeout", "fade_out"));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (!(entity.level() instanceof ServerLevel level)) return;
        StopSoundS2C payload = new StopSoundS2C(entity.getId(), entity.getX(), entity.getY(), entity.getZ(),
            cfg.sounds.orElse(List.of()), cfg.category.map(PlaySoundAction.Category::vanilla).orElse(null),
            Math.max(0, cfg.fadeOut.evalInt(entity)));
        if (cfg.selfOnly) {
            if (entity instanceof ServerPlayer player) ApoliNetwork.sendStopSound(player, payload);
            return;
        }
        for (ServerPlayer listener : level.players()) ApoliNetwork.sendStopSound(listener, payload);
    }
}
