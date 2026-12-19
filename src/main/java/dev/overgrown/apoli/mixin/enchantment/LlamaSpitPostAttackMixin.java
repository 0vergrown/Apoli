package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.LlamaSpit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LlamaSpit.class)
public abstract class LlamaSpitPostAttackMixin {
    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean apoli$spitPostAttack(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        boolean hurt = original.call(target, source, amount);
        if (hurt && EnchantmentEngine.active() && target.level() instanceof ServerLevel serverLevel) {
            EnchantmentEngine.doPostAttackEffects(serverLevel, target, source);
        }
        return hurt;
    }
}
