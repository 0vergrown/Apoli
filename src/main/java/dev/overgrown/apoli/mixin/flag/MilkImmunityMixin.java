package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.access.FinishingItem;
import dev.overgrown.apoli.power.builtin.MilkImmunityPower;
import net.minecraft.core.Holder;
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
    private Map<Holder<MobEffect>, MobEffectInstance> activeEffects;

    @Unique
    private int apoli$finishingItem;

    @Override
    public void apoli$addFinishingItem(int change) {
        apoli$finishingItem += change;
    }

    @WrapMethod(method = "removeAllEffects")
    private boolean apoli$milkImmunity(Operation<Boolean> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (apoli$finishingItem <= 0 || self.level().isClientSide()) return original.call();
        Map<Holder<MobEffect>, MobEffectInstance> kept = MilkImmunityPower.protectedEffects(self, activeEffects);
        if (kept.isEmpty()) return original.call();
        activeEffects.keySet().removeAll(kept.keySet());
        try {
            return original.call();
        } finally {
            activeEffects.putAll(kept);
        }
    }
}
