package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import net.minecraft.advancements.critereon.MobEffectsPredicate;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Map;
import java.util.function.Predicate;

public record EffectsPredicate(Map<Holder<MobEffect>, MobEffectsPredicate.MobEffectInstancePredicate> effectMap)
    implements Predicate<MobEffectInstance> {
    public static final Codec<EffectsPredicate> CODEC = Codec.unboundedMap(MobEffect.CODEC, MobEffectsPredicate.MobEffectInstancePredicate.CODEC)
        .xmap(EffectsPredicate::new, EffectsPredicate::effectMap);

    @Override
    public boolean test(MobEffectInstance instance) {
        MobEffectsPredicate.MobEffectInstancePredicate predicate = effectMap.get(instance.getEffect());
        return predicate != null && predicate.matches(instance);
    }
}
