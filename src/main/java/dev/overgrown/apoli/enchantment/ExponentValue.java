package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record ExponentValue(LevelBasedValue base, LevelBasedValue power) implements LevelBasedValue {
    public static final MapCodec<ExponentValue> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        LevelBasedValue.LAZY.fieldOf("base").forGetter(ExponentValue::base),
        LevelBasedValue.LAZY.fieldOf("power").forGetter(ExponentValue::power)
    ).apply(i, ExponentValue::new));

    @Override
    public float calculate(int level) {
        return (float) Math.pow(base.calculate(level), power.calculate(level));
    }

    @Override
    public MapCodec<ExponentValue> codec() {
        return CODEC;
    }
}
