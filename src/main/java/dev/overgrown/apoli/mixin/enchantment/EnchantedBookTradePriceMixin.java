package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import dev.overgrown.apoli.enchantment.EnchantmentData;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VillagerTrades.EnchantBookForEmeralds.class)
public abstract class EnchantedBookTradePriceMixin {
    @WrapOperation(method = "getOffer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;isTreasureOnly()Z"))
    private boolean apoli$doubleTradePrice(Enchantment enchantment, Operation<Boolean> original) {
        EnchantmentData data = EnchantmentData.of(enchantment);
        return data != null ? data.is(ApoliEnchantments.DOUBLE_TRADE_PRICE) : original.call(enchantment);
    }
}
