package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.access.FinishingItem;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Map;

@Mixin(LivingEntity.class)
public abstract class LivingEntityCureMixin {
    @WrapMethod(method = "curePotionEffects(Lnet/minecraft/world/item/ItemStack;)Z", remap = false)
    private boolean apoli$milkImmunity(ItemStack cure, Operation<Boolean> original) {
        FinishingItem finishing = (FinishingItem) this;
        Map<MobEffect, MobEffectInstance> kept = finishing.apoli$withholdEffects();
        try {
            return original.call(cure);
        } finally {
            finishing.apoli$returnEffects(kept);
        }
    }
}
