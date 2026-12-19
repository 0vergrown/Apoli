package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuSelectionMixin {
    @WrapOperation(method = "getEnchantmentList", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;selectEnchantment(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;IZ)Ljava/util/List;"))
    private List<EnchantmentInstance> apoli$tableSelection(RandomSource random, ItemStack stack, int cost, boolean treasure, Operation<List<EnchantmentInstance>> original) {
        TagKey<Enchantment> previous = ApoliEnchantments.beginSelection(ApoliEnchantments.IN_ENCHANTING_TABLE);
        try {
            return original.call(random, stack, cost, treasure);
        } finally {
            ApoliEnchantments.endSelection(previous);
        }
    }
}
