package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import net.minecraft.util.StringRepresentable;

public final class RamCondition implements ConditionType<EntityCtx, RamCondition.Cfg> {
    private static final long MEGABYTE = 1024L * 1024L;

    public enum Measure implements StringRepresentable {
        USED("used"),
        MAX("max");

        public static final Codec<Measure> CODEC = StringRepresentable.fromEnum(Measure::values);
        private final String name;

        Measure(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        long megabytes(Runtime runtime) {
            return switch (this) {
                case USED -> (runtime.totalMemory() - runtime.freeMemory()) / MEGABYTE;
                case MAX -> runtime.maxMemory() / MEGABYTE;
            };
        }
    }

    public record Cfg(Comparison comparison, float compareTo, Measure ramType) {}

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Comparison.CODEC.fieldOf("comparison").forGetter(Cfg::comparison),
        Codec.FLOAT.fieldOf("compare_to").forGetter(Cfg::compareTo),
        Measure.CODEC.fieldOf("ram_type").forGetter(Cfg::ramType)
    ).apply(i, Cfg::new));

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        return cfg.comparison.compare(cfg.ramType.megabytes(Runtime.getRuntime()), cfg.compareTo);
    }
}
