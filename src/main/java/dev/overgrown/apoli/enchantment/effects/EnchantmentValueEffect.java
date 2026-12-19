package dev.overgrown.apoli.enchantment.effects;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.LevelBasedValue;
import dev.overgrown.apoli.enchantment.TypeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;

import java.util.List;

public interface EnchantmentValueEffect {
    TypeRegistry<EnchantmentValueEffect> TYPES = new TypeRegistry<>("enchantment value effect", EnchantmentValueEffect::codec);
    Codec<EnchantmentValueEffect> CODEC = TYPES.codec();
    Codec<EnchantmentValueEffect> LAZY = ExtraCodecs.lazyInitializedCodec(() -> CODEC);

    static void bootstrap() {
        TYPES.register(new ResourceLocation("add"), Add.CODEC);
        TYPES.register(new ResourceLocation("all_of"), AllOf.CODEC);
        TYPES.register(new ResourceLocation("multiply"), Multiply.CODEC);
        TYPES.register(new ResourceLocation("remove_binomial"), RemoveBinomial.CODEC);
        TYPES.register(new ResourceLocation("set"), Set.CODEC);
        TYPES.register(new ResourceLocation("exponential"), ScaleExponentially.CODEC);
    }

    float process(int level, RandomSource random, float value);

    MapCodec<? extends EnchantmentValueEffect> codec();

    record Add(LevelBasedValue value) implements EnchantmentValueEffect {
        public static final MapCodec<Add> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("value").forGetter(Add::value)
        ).apply(i, Add::new));

        @Override
        public float process(int level, RandomSource random, float value) {
            return value + this.value.calculate(level);
        }

        @Override
        public MapCodec<Add> codec() {
            return CODEC;
        }
    }

    record AllOf(List<EnchantmentValueEffect> effects) implements EnchantmentValueEffect {
        public static final MapCodec<AllOf> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LAZY.listOf().fieldOf("effects").forGetter(AllOf::effects)
        ).apply(i, AllOf::new));

        @Override
        public float process(int level, RandomSource random, float value) {
            for (EnchantmentValueEffect effect : effects) value = effect.process(level, random, value);
            return value;
        }

        @Override
        public MapCodec<AllOf> codec() {
            return CODEC;
        }
    }

    record Multiply(LevelBasedValue factor) implements EnchantmentValueEffect {
        public static final MapCodec<Multiply> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("factor").forGetter(Multiply::factor)
        ).apply(i, Multiply::new));

        @Override
        public float process(int level, RandomSource random, float value) {
            return value * factor.calculate(level);
        }

        @Override
        public MapCodec<Multiply> codec() {
            return CODEC;
        }
    }

    record RemoveBinomial(LevelBasedValue chance) implements EnchantmentValueEffect {
        public static final MapCodec<RemoveBinomial> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("chance").forGetter(RemoveBinomial::chance)
        ).apply(i, RemoveBinomial::new));

        @Override
        public float process(int level, RandomSource random, float value) {
            float chance = this.chance.calculate(level);
            int removed = 0;
            for (int k = 0; k < value; k++) {
                if (random.nextFloat() < chance) removed++;
            }
            return value - removed;
        }

        @Override
        public MapCodec<RemoveBinomial> codec() {
            return CODEC;
        }
    }

    record Set(LevelBasedValue value) implements EnchantmentValueEffect {
        public static final MapCodec<Set> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("value").forGetter(Set::value)
        ).apply(i, Set::new));

        @Override
        public float process(int level, RandomSource random, float value) {
            return this.value.calculate(level);
        }

        @Override
        public MapCodec<Set> codec() {
            return CODEC;
        }
    }

    record ScaleExponentially(LevelBasedValue base, LevelBasedValue exponent) implements EnchantmentValueEffect {
        public static final MapCodec<ScaleExponentially> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("base").forGetter(ScaleExponentially::base),
            LevelBasedValue.CODEC.fieldOf("exponent").forGetter(ScaleExponentially::exponent)
        ).apply(i, ScaleExponentially::new));

        @Override
        public float process(int level, RandomSource random, float value) {
            return (float) (value * Math.pow(base.calculate(level), exponent.calculate(level)));
        }

        @Override
        public MapCodec<ScaleExponentially> codec() {
            return CODEC;
        }
    }
}
