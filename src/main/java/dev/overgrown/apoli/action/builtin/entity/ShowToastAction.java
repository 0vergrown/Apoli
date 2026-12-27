package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.IconData;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.network.payload.ShowToastS2C;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class ShowToastAction implements ActionType<EntityCtx, ShowToastAction.Cfg> {
    private static final Expression DEFAULT_DURATION = Expression.constant(100.0);

    private static final Codec<ResourceLocation> TEXTURE_CODEC = IdCodecs.ID.xmap(
        id -> id.getPath().isEmpty() ? ShowToastS2C.DEFAULT_TEXTURE : id, id -> id);

    public record Cfg(Component title, Component description, ResourceLocation texture, IconData icon, Expression duration) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            TextComponent.CODEC.fieldOf("title").forGetter(Cfg::title),
            TextComponent.CODEC.fieldOf("description").forGetter(Cfg::description),
            LoggedOptionalField.of("texture", TEXTURE_CODEC, ShowToastS2C.DEFAULT_TEXTURE).forGetter(Cfg::texture),
            LoggedOptionalField.of("icon", IconData.CODEC, IconData.EMPTY).forGetter(Cfg::icon),
            LoggedOptionalField.of("duration", Expression.INT_OR_EXPR, DEFAULT_DURATION).forGetter(Cfg::duration)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.raw() instanceof ServerPlayer player)) return;
        ApoliNetwork.sendToast(player, new ShowToastS2C(
            StrFill.component(cfg.title, player),
            StrFill.component(cfg.description, player),
            cfg.texture,
            cfg.icon,
            Math.max(0, cfg.duration.evalInt(player))));
    }
}
