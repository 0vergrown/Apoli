package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.animal.horse.SkeletonTrapGoal;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SkeletonTrapGoal.class)
public abstract class SkeletonTrapEnchantmentProviderMixin {
    @WrapOperation(method = "createSkeleton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;enchantItem(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;IZ)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack apoli$spawnEquipment(RandomSource random, ItemStack stack, int cost, boolean treasure, Operation<ItemStack> original,
                                           @Local(argsOnly = true) DifficultyInstance difficulty) {
        if (!EnchantmentEngine.active()) return original.call(random, stack, cost, treasure);
        EnchantmentHooks.applyProvider(EnchantmentHooks.MOB_SPAWN_EQUIPMENT, stack, random, difficulty.getSpecialMultiplier());
        return stack;
    }
}
