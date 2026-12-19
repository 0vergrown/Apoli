package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Optional;
import java.util.function.Predicate;

public record EffectInstanceTest(MinMaxBounds.Ints amplifier, MinMaxBounds.Ints duration,
                                 Optional<Boolean> ambient, Optional<Boolean> visible) implements Predicate<MobEffectInstance> {
    public static final Codec<EffectInstanceTest> CODEC = RecordCodecBuilder.create(i -> i.group(
        BrewingCodecs.optional("amplifier", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(EffectInstanceTest::amplifier),
        BrewingCodecs.optional("duration", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(EffectInstanceTest::duration),
        LoggedOptionalField.strict("ambient", Codec.BOOL).forGetter(EffectInstanceTest::ambient),
        LoggedOptionalField.strict("visible", Codec.BOOL).forGetter(EffectInstanceTest::visible)
    ).apply(i, EffectInstanceTest::new));

    @Override
    public boolean test(MobEffectInstance instance) {
        if (!amplifier.matches(instance.getAmplifier()) || !duration.matches(instance.getDuration())) return false;
        if (ambient.isPresent() && ambient.get() != instance.isAmbient()) return false;
        return visible.isEmpty() || visible.get() == instance.isVisible();
    }
}
