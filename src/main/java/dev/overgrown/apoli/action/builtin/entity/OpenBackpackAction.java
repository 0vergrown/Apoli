package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.backpack.Backpacks;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.gui.ApoliMenus;
import dev.overgrown.apoli.power.builtin.BackpackPower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class OpenBackpackAction implements ActionType<EntityCtx, OpenBackpackAction.Cfg> {
    public record Cfg(Optional<ResourceLocation> power) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("power", IdCodecs.ID).forGetter(Cfg::power)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!Backpacks.PRESENT || !(ctx.entity() instanceof ServerPlayer player)) return;
        if (cfg.power.isPresent()) {
            BackpackPower.open(cfg.power.get(), player);
        } else if (!Backpacks.first(player).isEmpty()) {
            ApoliMenus.open(player, () -> Backpacks.openFirst(player));
        }
    }
}
