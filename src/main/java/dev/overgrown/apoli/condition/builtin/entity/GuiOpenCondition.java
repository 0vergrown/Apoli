package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.power.builtin.GuiPower;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public final class GuiOpenCondition implements ConditionType<EntityCtx, GuiOpenCondition.Cfg> {
    public record Cfg(Optional<ResourceLocation> gui) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.optionalFieldOf("gui").forGetter(Cfg::gui)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        GuiMenu menu = GuiPower.openMenu(ctx.entity());
        return menu != null && (cfg.gui().isEmpty() || menu.named(cfg.gui().get()));
    }
}
