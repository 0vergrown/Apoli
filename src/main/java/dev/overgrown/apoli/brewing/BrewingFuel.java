package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record BrewingFuel(ResolvableInt uses, ResolvableFloat speedMultiplier) {
    public static final String TAG = "BrewingFuel";
    public static final int DEFAULT_USES_FALLBACK = 0;
    public static final float DEFAULT_SPEED_FALLBACK = 1.0F;

    public static final BrewingFuel BLAZE_POWDER = new BrewingFuel(
        ResolvableInt.reference(ContextNumbers.BREWING_USES_DEFAULT),
        ResolvableFloat.reference(ContextNumbers.BREWING_SPEED_DEFAULT));

    public static final Codec<BrewingFuel> CODEC = RecordCodecBuilder.create(i -> i.group(
        ResolvableInt.CODEC.fieldOf("uses").forGetter(BrewingFuel::uses),
        ResolvableFloat.CODEC.fieldOf("speed_multiplier").forGetter(BrewingFuel::speedMultiplier)
    ).apply(i, BrewingFuel::new));

    public int resolveUses() {
        return uses.get(DEFAULT_USES_FALLBACK);
    }

    public float resolveSpeedMultiplier() {
        return speedMultiplier.get(DEFAULT_SPEED_FALLBACK);
    }
}
