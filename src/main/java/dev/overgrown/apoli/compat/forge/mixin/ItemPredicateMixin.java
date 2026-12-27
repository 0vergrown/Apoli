package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.ModifyEnchantmentLevelHandler;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(ItemPredicate.class)
public abstract class ItemPredicateMixin {
    @ModifyExpressionValue(method = "matches(Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getAllEnchantments()Ljava/util/Map;", remap = false))
    private Map<Enchantment, Integer> apoli$modifyMatchedEnchantments(Map<Enchantment, Integer> original, @Local(argsOnly = true) ItemStack stack) {
        return ModifyEnchantmentLevelHandler.enchantmentsInContext(null, stack, original);
    }
}
