package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerSneakingSpeedMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getSneakingSpeedBonus(Lnet/minecraft/world/entity/LivingEntity;)F"))
    private float apoli$sneakingSpeed(LivingEntity living, Operation<Float> original) {
        float java = EnchantmentEngine.drives(Enchantments.SWIFT_SNEAK) ? 0.0F : original.call(living);
        return java + (float) ApoliAttributes.value(living, ApoliAttributes.SNEAKING_SPEED) - (float) ApoliAttributes.SNEAKING_SPEED.getDefaultValue();
    }
}
