package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEffectComponents;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperEffectsMixin {
    @ModifyReturnValue(method = "hasBindingCurse", at = @At("RETURN"))
    private static boolean apoli$preventArmorChange(boolean original, @Local(argsOnly = true) ItemStack stack) {
        if (!EnchantmentEngine.active()) return original;
        return original && !EnchantmentEngine.drives(Enchantments.BINDING_CURSE)
            || EnchantmentEngine.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    @ModifyReturnValue(method = "hasVanishingCurse", at = @At("RETURN"))
    private static boolean apoli$preventEquipmentDrop(boolean original, @Local(argsOnly = true) ItemStack stack) {
        if (!EnchantmentEngine.active()) return original;
        return original && !EnchantmentEngine.drives(Enchantments.VANISHING_CURSE)
            || EnchantmentEngine.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP);
    }
}
