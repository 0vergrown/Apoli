package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityEnchantmentEngineMixin {
    @ModifyReturnValue(method = "isInvulnerableTo", at = @At("RETURN"))
    private boolean apoli$enchantmentImmunity(boolean original, @Local(argsOnly = true) DamageSource source) {
        if (original || !((Object) this instanceof LivingEntity living) || !(living.level() instanceof ServerLevel serverLevel)) return original;
        return EnchantmentEngine.isImmuneToDamage(serverLevel, living, source);
    }

    @WrapOperation(method = "setSecondsOnFire", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/ProtectionEnchantment;getFireAfterDampener(Lnet/minecraft/world/entity/LivingEntity;I)I"))
    private int apoli$burningTime(LivingEntity living, int ticks, Operation<Integer> original) {
        int dampened = EnchantmentEngine.drives(Enchantments.FIRE_PROTECTION) ? ticks : original.call(living, ticks);
        double time = ApoliAttributes.value(living, ApoliAttributes.BURNING_TIME);
        return time == 1.0 ? dampened : Mth.ceil(dampened * time);
    }

    @Inject(method = "doEnchantDamageEffects", at = @At("TAIL"))
    private void apoli$postAttack(LivingEntity attacker, Entity target, CallbackInfo ci) {
        if (EnchantmentEngine.active() && attacker.level() instanceof ServerLevel serverLevel) {
            EnchantmentEngine.doPostAttackEffects(serverLevel, target, EnchantmentHooks.attackSource(attacker, target));
        }
    }
}
