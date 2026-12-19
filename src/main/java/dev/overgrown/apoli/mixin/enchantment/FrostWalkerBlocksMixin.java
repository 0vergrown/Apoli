package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.MagmaBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({MagmaBlock.class, CampfireBlock.class})
public abstract class FrostWalkerBlocksMixin {
    @WrapOperation(method = {"stepOn", "entityInside"}, require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;hasFrostWalker(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean apoli$burnFromStepping(LivingEntity living, Operation<Boolean> original) {
        if (!EnchantmentEngine.drives(Enchantments.FROST_WALKER)) return original.call(living);
        if (!((Object) this instanceof CampfireBlock) || !(living.level() instanceof ServerLevel serverLevel)) return false;
        return EnchantmentEngine.isImmuneToDamage(serverLevel, living, living.damageSources().hotFloor());
    }
}
