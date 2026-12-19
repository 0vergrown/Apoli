package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.InfestedBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({BeehiveBlock.class, IceBlock.class, InfestedBlock.class})
public abstract class SilkTouchTagBlocksMixin {
    @Unique
    private TagKey<Enchantment> apoli$preventingTag() {
        Object self = this;
        if (self instanceof BeehiveBlock) return ApoliEnchantments.PREVENTS_BEE_SPAWNS_WHEN_MINING;
        if (self instanceof IceBlock) return ApoliEnchantments.PREVENTS_ICE_MELTING;
        return ApoliEnchantments.PREVENTS_INFESTED_SPAWNS;
    }

    @WrapOperation(method = {"playerDestroy", "spawnAfterBreak"}, require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$preventingEnchantment(Enchantment enchantment, ItemStack stack, Operation<Integer> original) {
        if (!EnchantmentEngine.active()) return original.call(enchantment, stack);
        return EnchantmentEngine.hasTag(stack, apoli$preventingTag()) ? 1 : 0;
    }
}
