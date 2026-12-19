package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Block.class)
public abstract class BlockExperienceEnchantmentMixin {
    @WrapOperation(method = "tryDropExperience", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$javaSilkTouch(Enchantment enchantment, ItemStack stack, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, stack);
    }

    @ModifyExpressionValue(method = "tryDropExperience", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/valueproviders/IntProvider;sample(Lnet/minecraft/util/RandomSource;)I"))
    private int apoli$blockExperience(int experience, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEngine.active() ? EnchantmentEngine.processBlockExperience(level, stack, experience) : experience;
    }
}
