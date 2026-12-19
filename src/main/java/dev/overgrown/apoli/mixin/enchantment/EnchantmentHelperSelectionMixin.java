package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import dev.overgrown.apoli.enchantment.EnchantmentData;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperSelectionMixin {
    @WrapOperation(method = "getAvailableEnchantmentResults", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/Enchantment;isTreasureOnly()Z"))
    private static boolean apoli$selectionTreasure(Enchantment enchantment, Operation<Boolean> original) {
        if (EnchantmentData.of(enchantment) != null && ApoliEnchantments.selection() != null) return false;
        return original.call(enchantment);
    }

    @WrapOperation(method = "getAvailableEnchantmentResults", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/Enchantment;isDiscoverable()Z"))
    private static boolean apoli$selectionTag(Enchantment enchantment, Operation<Boolean> original) {
        EnchantmentData data = EnchantmentData.of(enchantment);
        TagKey<Enchantment> selection = ApoliEnchantments.selection();
        if (data != null && selection != null) return data.is(selection);
        return original.call(enchantment);
    }

    @WrapOperation(method = "getAvailableEnchantmentResults", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentCategory;canEnchant(Lnet/minecraft/world/item/Item;)Z"))
    private static boolean apoli$primaryItem(EnchantmentCategory category, Item item, Operation<Boolean> original,
                                             @Local Enchantment enchantment, @Local(argsOnly = true) ItemStack stack) {
        EnchantmentData data = EnchantmentData.of(enchantment);
        if (data != null) return data.definition().isPrimaryItem(stack);
        return original.call(category, item);
    }
}
