package dev.overgrown.apoli.enchantment;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;

import java.util.List;

public interface LevelBasedValue {
    TypeRegistry<LevelBasedValue> TYPES = new TypeRegistry<>("level based value", LevelBasedValue::codec);
    Codec<LevelBasedValue> LAZY = ExtraCodecs.lazyInitializedCodec(() -> LevelBasedValue.CODEC);
    Codec<LevelBasedValue> CODEC = Codec.either(Constant.CODEC, TYPES.codec()).xmap(
        either -> either.map(constant -> constant, value -> value),
        value -> value instanceof Constant constant ? Either.left(constant) : Either.right(value));

    static void bootstrap() {
        TYPES.register(new ResourceLocation("clamped"), Clamped.CODEC);
        TYPES.register(new ResourceLocation("fraction"), Fraction.CODEC);
        TYPES.register(new ResourceLocation("levels_squared"), LevelsSquared.CODEC);
        TYPES.register(new ResourceLocation("linear"), Linear.CODEC);
        TYPES.register(new ResourceLocation("lookup"), Lookup.CODEC);
        TYPES.register(new ResourceLocation("exponent"), ExponentValue.CODEC);
    }

    static Constant constant(float value) {
        return new Constant(value);
    }

    static Linear perLevel(float base, float perLevelAboveFirst) {
        return new Linear(base, perLevelAboveFirst);
    }

    float calculate(int level);

    MapCodec<? extends LevelBasedValue> codec();

    record Clamped(LevelBasedValue value, float min, float max) implements LevelBasedValue {
        public static final MapCodec<Clamped> CODEC = ExtraCodecs.validate(RecordCodecBuilder.<Clamped>mapCodec(i -> i.group(
            LAZY.fieldOf("value").forGetter(Clamped::value),
            Codec.FLOAT.fieldOf("min").forGetter(Clamped::min),
            Codec.FLOAT.fieldOf("max").forGetter(Clamped::max)
        ).apply(i, Clamped::new)), clamped -> clamped.max <= clamped.min
            ? DataResult.error(() -> "Max must be larger than min, min: " + clamped.min + ", max: " + clamped.max)
            : DataResult.success(clamped));

        @Override
        public float calculate(int level) {
            return Mth.clamp(value.calculate(level), min, max);
        }

        @Override
        public MapCodec<Clamped> codec() {
            return CODEC;
        }
    }

    record Constant(float value) implements LevelBasedValue {
        public static final Codec<Constant> CODEC = Codec.FLOAT.xmap(Constant::new, Constant::value);
        public static final MapCodec<Constant> TYPED_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("value").forGetter(Constant::value)
        ).apply(i, Constant::new));

        @Override
        public float calculate(int level) {
            return value;
        }

        @Override
        public MapCodec<Constant> codec() {
            return TYPED_CODEC;
        }
    }

    record Fraction(LevelBasedValue numerator, LevelBasedValue denominator) implements LevelBasedValue {
        public static final MapCodec<Fraction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LAZY.fieldOf("numerator").forGetter(Fraction::numerator),
            LAZY.fieldOf("denominator").forGetter(Fraction::denominator)
        ).apply(i, Fraction::new));

        @Override
        public float calculate(int level) {
            float below = denominator.calculate(level);
            return below == 0.0F ? 0.0F : numerator.calculate(level) / below;
        }

        @Override
        public MapCodec<Fraction> codec() {
            return CODEC;
        }
    }

    record LevelsSquared(float added) implements LevelBasedValue {
        public static final MapCodec<LevelsSquared> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("added").forGetter(LevelsSquared::added)
        ).apply(i, LevelsSquared::new));

        @Override
        public float calculate(int level) {
            return Mth.square(level) + added;
        }

        @Override
        public MapCodec<LevelsSquared> codec() {
            return CODEC;
        }
    }

    record Linear(float base, float perLevelAboveFirst) implements LevelBasedValue {
        public static final MapCodec<Linear> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.fieldOf("base").forGetter(Linear::base),
            Codec.FLOAT.fieldOf("per_level_above_first").forGetter(Linear::perLevelAboveFirst)
        ).apply(i, Linear::new));

        @Override
        public float calculate(int level) {
            return base + perLevelAboveFirst * (level - 1);
        }

        @Override
        public MapCodec<Linear> codec() {
            return CODEC;
        }
    }

    record Lookup(List<Float> values, LevelBasedValue fallback) implements LevelBasedValue {
        public static final MapCodec<Lookup> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.listOf().fieldOf("values").forGetter(Lookup::values),
            LAZY.fieldOf("fallback").forGetter(Lookup::fallback)
        ).apply(i, Lookup::new));

        @Override
        public float calculate(int level) {
            return level <= values.size() ? values.get(level - 1) : fallback.calculate(level);
        }

        @Override
        public MapCodec<Lookup> codec() {
            return CODEC;
        }
    }
}
