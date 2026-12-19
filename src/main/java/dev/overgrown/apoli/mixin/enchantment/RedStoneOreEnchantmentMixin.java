package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.RedStoneOreBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(RedStoneOreBlock.class)
public abstract class RedStoneOreEnchantmentMixin {
    @WrapOperation(method = "spawnAfterBreak", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$javaSilkTouch(Enchantment enchantment, ItemStack stack, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, stack);
    }

    @ModifyArg(method = "spawnAfterBreak", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/RedStoneOreBlock;popExperience(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;I)V"), index = 2)
    private int apoli$blockExperience(int experience, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEngine.active() ? EnchantmentEngine.processBlockExperience(level, stack, experience) : experience;
    }
}
