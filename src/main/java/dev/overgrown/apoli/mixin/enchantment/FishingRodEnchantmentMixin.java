package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.FishingLureAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingRodItem.class)
public abstract class FishingRodEnchantmentMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFishingSpeedBonus(Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$javaLure(ItemStack stack, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.FISHING_SPEED) ? 0 : original.call(stack);
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFishingLuckBonus(Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$fishingLuck(ItemStack stack, Operation<Integer> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) Player player) {
        int java = EnchantmentEngine.drives(Enchantments.FISHING_LUCK) ? 0 : original.call(stack);
        if (!EnchantmentEngine.active() || !(level instanceof ServerLevel serverLevel)) return java;
        return java + EnchantmentEngine.getFishingLuckBonus(serverLevel, stack, player);
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean apoli$lureTime(Level level, Entity hook, Operation<Boolean> original, @Local(argsOnly = true) Player player, @Local ItemStack stack) {
        if (EnchantmentEngine.active() && level instanceof ServerLevel serverLevel && hook instanceof FishingHook) {
            ((FishingLureAccess) hook).apoli$setLureTicks((int) (EnchantmentEngine.getFishingTimeReduction(serverLevel, stack, player) * 20.0F));
        }
        return original.call(level, hook);
    }
}
