package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VillagerTrades.EnchantedItemForEmeralds.class)
public abstract class EnchantedItemTradeSelectionMixin {
    @WrapOperation(method = "getOffer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;enchantItem(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;IZ)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack apoli$tradedEquipment(RandomSource random, ItemStack stack, int cost, boolean treasure, Operation<ItemStack> original) {
        TagKey<Enchantment> previous = ApoliEnchantments.beginSelection(ApoliEnchantments.ON_TRADED_EQUIPMENT);
        try {
            return original.call(random, stack, cost, treasure);
        } finally {
            ApoliEnchantments.endSelection(previous);
        }
    }
}
