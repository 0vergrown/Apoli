package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class CloseGuiAction implements ActionType<EntityCtx, CloseGuiAction.Cfg> {
    public record Cfg(Optional<ResourceLocation> gui) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.optionalFieldOf("gui").forGetter(Cfg::gui)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.entity() instanceof ServerPlayer player)) return;
        GuiMenu menu = GuiPower.openMenu(player);
        if (menu == null || menu.closing()) return;
        if (cfg.gui().isPresent() && !menu.named(cfg.gui().get())) return;
        player.closeContainer();
    }
}
