package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.RamTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RamTarget.class)
public abstract class RamTargetPostAttackMixin {
    @WrapOperation(method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/animal/goat/Goat;J)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean apoli$ramPostAttack(LivingEntity target, DamageSource source, float amount, Operation<Boolean> original) {
        boolean hurt = original.call(target, source, amount);
        if (hurt && EnchantmentEngine.active() && target.level() instanceof ServerLevel serverLevel) {
            EnchantmentEngine.doPostAttackEffects(serverLevel, target, source);
        }
        return hurt;
    }
}
