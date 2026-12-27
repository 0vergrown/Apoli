package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.access.FinishingItem;
import dev.overgrown.apoli.power.builtin.MilkImmunityPower;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Map;

@Mixin(LivingEntity.class)
public abstract class MilkImmunityMixin implements FinishingItem {

    @Shadow
    @Final
    private Map<MobEffect, MobEffectInstance> activeEffects;

    @Unique
    private int apoli$finishingItem;

    @Override
    public void apoli$addFinishingItem(int change) {
        apoli$finishingItem += change;
    }

    @Override
    public Map<MobEffect, MobEffectInstance> apoli$withholdEffects() {
        LivingEntity self = (LivingEntity) (Object) this;
        if (apoli$finishingItem <= 0 || self.level().isClientSide()) return Map.of();
        Map<MobEffect, MobEffectInstance> kept = MilkImmunityPower.protectedEffects(self, activeEffects);
        if (!kept.isEmpty()) activeEffects.keySet().removeAll(kept.keySet());
        return kept;
    }

    @Override
    public void apoli$returnEffects(Map<MobEffect, MobEffectInstance> kept) {
        if (!kept.isEmpty()) activeEffects.putAll(kept);
    }

    @WrapMethod(method = "removeAllEffects")
    private boolean apoli$milkImmunity(Operation<Boolean> original) {
        Map<MobEffect, MobEffectInstance> kept = apoli$withholdEffects();
        try {
            return original.call();
        } finally {
            apoli$returnEffects(kept);
        }
    }
}
