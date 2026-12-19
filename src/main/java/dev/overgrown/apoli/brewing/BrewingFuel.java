package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

public record BrewingFuel(ResolvableInt uses, ResolvableFloat speedMultiplier) {
    public static final int DEFAULT_USES_FALLBACK = 0;
    public static final float DEFAULT_SPEED_FALLBACK = 1.0F;

    public static final BrewingFuel BLAZE_POWDER = new BrewingFuel(
        ResolvableInt.reference(ContextNumbers.BREWING_USES_DEFAULT),
        ResolvableFloat.reference(ContextNumbers.BREWING_SPEED_DEFAULT));

    public static final Codec<BrewingFuel> CODEC = RecordCodecBuilder.create(i -> i.group(
        ResolvableInt.CODEC.fieldOf("uses").forGetter(BrewingFuel::uses),
        ResolvableFloat.CODEC.fieldOf("speed_multiplier").forGetter(BrewingFuel::speedMultiplier)
    ).apply(i, BrewingFuel::new));

    public static final StreamCodec<ByteBuf, BrewingFuel> STREAM_CODEC = StreamCodec.composite(
        ResolvableInt.STREAM_CODEC, BrewingFuel::uses,
        ResolvableFloat.STREAM_CODEC, BrewingFuel::speedMultiplier,
        BrewingFuel::new);

    public int resolveUses() {
        return uses.get(DEFAULT_USES_FALLBACK);
    }

    public float resolveSpeedMultiplier() {
        return speedMultiplier.get(DEFAULT_SPEED_FALLBACK);
    }
}
