package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DecoratedPotBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DecoratedPotBlock.class)
public abstract class DecoratedPotEnchantmentMixin {
    @WrapOperation(method = "playerWillDestroy", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;hasSilkTouch(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean apoli$preventsShattering(ItemStack stack, Operation<Boolean> original) {
        if (!EnchantmentEngine.active()) return original.call(stack);
        return EnchantmentEngine.hasTag(stack, ApoliEnchantments.PREVENTS_DECORATED_POT_SHATTERING);
    }
}
