package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.List;

public record EffectCollectionPredicate(List<EffectsPredicate> contains, List<Count> counts, MinMaxBounds.Ints size) {
    public record Count(EffectsPredicate test, MinMaxBounds.Ints count) {
        public static final Codec<Count> CODEC = RecordCodecBuilder.create(i -> i.group(
            EffectsPredicate.CODEC.fieldOf("test").forGetter(Count::test),
            BrewingCodecs.INTS.fieldOf("count").forGetter(Count::count)
        ).apply(i, Count::new));
    }

    public static final Codec<EffectCollectionPredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        BrewingCodecs.optional("contains", EffectsPredicate.CODEC.listOf(), List.of()).forGetter(EffectCollectionPredicate::contains),
        BrewingCodecs.optional("count", Count.CODEC.listOf(), List.of()).forGetter(EffectCollectionPredicate::counts),
        BrewingCodecs.optional("size", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(EffectCollectionPredicate::size)
    ).apply(i, EffectCollectionPredicate::new));

    public boolean test(List<MobEffectInstance> values) {
        if (!contains.isEmpty() && !containsAll(values)) return false;
        for (Count count : counts) {
            int matched = 0;
            for (MobEffectInstance value : values) {
                if (count.test().test(value)) matched++;
            }
            if (!count.count().matches(matched)) return false;
        }
        return size.matches(values.size());
    }

    private boolean containsAll(List<MobEffectInstance> values) {
        int tests = contains.size();
        if (tests == 1) {
            EffectsPredicate only = contains.get(0);
            for (MobEffectInstance value : values) {
                if (only.test(value)) return true;
            }
            return false;
        }
        boolean[] matched = new boolean[tests];
        int remaining = tests;
        for (MobEffectInstance value : values) {
            for (int i = 0; i < tests; i++) {
                if (!matched[i] && contains.get(i).test(value)) {
                    matched[i] = true;
                    remaining--;
                }
            }
            if (remaining == 0) return true;
        }
        return false;
    }
}
