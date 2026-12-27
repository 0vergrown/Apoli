package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentData;
import dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @ModifyReturnValue(method = "getTagEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I",
        at = @At("RETURN"), remap = false)
    private static int apoli$modifyItemLevel(int original, Enchantment enchantment, ItemStack stack) {
        return ModifyEnchantmentLevelHandler.level(stack, enchantment, original);
    }

    @ModifyExpressionValue(method = "runIterationOnItem(Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentVisitor;Lnet/minecraft/world/item/ItemStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getAllEnchantments()Ljava/util/Map;", remap = false))
    private static Map<Enchantment, Integer> apoli$modifyIteratedEnchantments(Map<Enchantment, Integer> original,
                                                                              @Local(argsOnly = true) ItemStack stack) {
        return ModifyEnchantmentLevelHandler.enchantmentsInContext(null, stack, original);
    }

    @WrapOperation(method = "getAvailableEnchantmentResults", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/Enchantment;canApplyAtEnchantingTable(Lnet/minecraft/world/item/ItemStack;)Z", remap = false))
    private static boolean apoli$primaryItem(Enchantment enchantment, ItemStack stack, Operation<Boolean> original) {
        return EnchantmentData.acceptsAtTable(enchantment, stack, original.call(enchantment, stack));
    }
}
