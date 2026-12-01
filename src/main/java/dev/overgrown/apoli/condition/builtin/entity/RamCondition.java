package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;

public class RamCondition implements ConditionType<EntityCtx, RamCondition.Cfg> {
    public record Cfg(Comparison comparison, float compareTo, String ramType) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                Comparison.CODEC.fieldOf("comparison").forGetter(Cfg::comparison),
                Codec.FLOAT.fieldOf("compare_to").forGetter(Cfg::compareTo),
                Codec.STRING.fieldOf("ram_type").forGetter(Cfg::ramType)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx entityCtx) {
        Runtime runtime = Runtime.getRuntime();
        long maxBytes = runtime.maxMemory();
        long totalBytes = runtime.totalMemory();
        long freeBytes = runtime.freeMemory();
        long usedBytes = totalBytes - freeBytes;

        long maxMb = maxBytes / (1024L * 1024L);
        long usedMb = usedBytes / (1024L * 1024L);

        if (cfg.ramType.equals("used")) {
            return cfg.comparison.compare(usedMb, cfg.compareTo);
        } else if (cfg.ramType.equals("max")) {
            return cfg.comparison.compare(maxMb, cfg.compareTo);
        }

        return false;
    }
}
