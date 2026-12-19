package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.effects.EnchantmentExplosionCalculator;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Explosion.class)
public abstract class ExplosionEnchantmentMixin {
    @Shadow
    @Final
    private ExplosionDamageCalculator damageCalculator;

    @WrapWithCondition(method = "explode", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean apoli$enchantmentExplosionDamage(Entity entity, DamageSource source, float amount) {
        return !(this.damageCalculator instanceof EnchantmentExplosionCalculator calculator) || calculator.damagesEntities();
    }

    @WrapOperation(method = "explode", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/ProtectionEnchantment;getExplosionKnockbackAfterDampener(Lnet/minecraft/world/entity/LivingEntity;D)D"))
    private double apoli$explosionKnockbackResistance(LivingEntity living, double knockback, Operation<Double> original) {
        double dampened = EnchantmentEngine.drives(Enchantments.BLAST_PROTECTION) ? knockback : original.call(living, knockback);
        double resistance = ApoliAttributes.value(living, ApoliAttributes.EXPLOSION_KNOCKBACK_RESISTANCE);
        return resistance == 0.0 ? dampened : dampened * (1.0 - resistance);
    }

    @ModifyExpressionValue(method = "explode", at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 2))
    private Vec3 apoli$knockbackMultiplier(Vec3 knockback, @Local Entity entity) {
        if (!(this.damageCalculator instanceof EnchantmentExplosionCalculator calculator)) return knockback;
        double multiplier = calculator.knockbackMultiplier();
        return multiplier == 1.0 ? knockback : knockback.scale(multiplier);
    }
}
