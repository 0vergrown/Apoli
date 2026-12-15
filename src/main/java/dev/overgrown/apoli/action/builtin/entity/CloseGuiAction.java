package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;

public final class CloseGuiAction implements ActionType<EntityCtx, CloseGuiAction.Cfg> {
    public record Cfg(Optional<ResourceLocation> gui) {}

    private static final MapCodec<Cfg> CODEC = AliasingMapCodec.wrap(RecordCodecBuilder.mapCodec(i -> i.group(
        IdCodecs.ID.optionalFieldOf("gui").forGetter(Cfg::gui)
    ).apply(i, Cfg::new)), Map.of("power", "gui"));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        GuiMenu menu = GuiPower.openMenu(player);
        if (menu != null && (cfg.gui().isEmpty() || menu.named(cfg.gui().get()))) menu.requestClose();
    }
}
