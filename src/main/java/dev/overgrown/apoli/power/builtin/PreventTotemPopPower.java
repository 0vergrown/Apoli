package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.DamageCondition;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

public final class PreventTotemPopPower extends PowerType<PreventTotemPopPower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("prevent_totem_pop");

    public record Config(Optional<DamageCondition> damageCondition) {}

    @Override
    public MapCodec<Config> configCodec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("damage_condition", DamageCondition.CODEC).forGetter(Config::damageCondition)
        ).apply(i, Config::new));
    }
}
