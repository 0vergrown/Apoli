package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;

import java.util.function.IntSupplier;

public final class FpsCondition implements ConditionType<EntityCtx, FpsCondition.Cfg> {
    public record Cfg(Comparison comparison, float compareTo) {}

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Comparison.CODEC.fieldOf("comparison").forGetter(Cfg::comparison),
        Codec.FLOAT.fieldOf("compare_to").forGetter(Cfg::compareTo)
    ).apply(i, Cfg::new));

    private static IntSupplier fps = () -> -1;

    public static void setClientFps(IntSupplier source) {
        fps = source;
    }

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        int now = fps.getAsInt();
        return now >= 0 && cfg.comparison.compare(now, cfg.compareTo);
    }
}
