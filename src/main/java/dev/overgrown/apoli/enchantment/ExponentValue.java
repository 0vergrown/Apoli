package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.enchantment.LevelBasedValue;

public record ExponentValue(LevelBasedValue base, LevelBasedValue power) implements LevelBasedValue {
    public static final MapCodec<ExponentValue> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        LevelBasedValue.CODEC.fieldOf("base").forGetter(ExponentValue::base),
        LevelBasedValue.CODEC.fieldOf("power").forGetter(ExponentValue::power)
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
