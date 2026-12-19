package dev.overgrown.apoli.mixin.effects;

import dev.overgrown.apoli.effects.CustomMobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class OnEffectUpdateCustomEffectMixin {
    @Inject(method = "onEffectUpdated", at = @At(value = "HEAD"))
    private void apoli$onUpdateEffect(MobEffectInstance mobEffectInstance, boolean forced, @Nullable Entity source, CallbackInfo ci) {
        if (forced && mobEffectInstance.getEffect().value() instanceof CustomMobEffect effect && effect.hasAmplifierPowers()) {
            effect.syncPowers((LivingEntity) (Object) this, mobEffectInstance.getAmplifier());
        }
    }
}
