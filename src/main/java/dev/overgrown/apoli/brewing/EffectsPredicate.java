package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Map;
import java.util.function.Predicate;

public record EffectsPredicate(Map<ResourceLocation, EffectInstanceTest> effectMap) implements Predicate<MobEffectInstance> {
    public static final Codec<EffectsPredicate> CODEC = Codec.unboundedMap(ResourceLocation.CODEC, EffectInstanceTest.CODEC)
        .xmap(EffectsPredicate::new, EffectsPredicate::effectMap);

    @Override
    public boolean test(MobEffectInstance instance) {
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(instance.getEffect());
        EffectInstanceTest test = id == null ? null : effectMap.get(id);
        return test != null && test.test(instance);
    }
}
