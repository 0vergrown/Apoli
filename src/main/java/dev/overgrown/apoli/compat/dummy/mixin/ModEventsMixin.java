package dev.overgrown.apoli.compat.dummy.mixin;

import dev.overgrown.apoli.compat.dummy.DamageNumbers;
import net.mehvahdjukaar.dummmmmmy.common.ModEvents;
import net.mehvahdjukaar.dummmmmmy.common.TargetDummyEntity;
import net.mehvahdjukaar.dummmmmmy.configs.CommonConfigs;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModEvents.class)
public abstract class ModEventsMixin {

    @Inject(method = "onEntityDamage", at = @At("HEAD"))
    private static void apoli$showDamagePowers(LivingEntity target, float amount, DamageSource source, CallbackInfo ci) {
        apoli$show(target, amount, source, CommonConfigs.DAMAGE_NUMBERS_MODE.get());
    }

    @Inject(method = "onEntityHeal", at = @At("HEAD"))
    private static void apoli$showHealingPowers(LivingEntity entity, float amount, CallbackInfo ci) {
        apoli$show(entity, -amount, null, CommonConfigs.HEALING_NUMBERS_MODE.get());
    }

    @Unique
    private static void apoli$show(LivingEntity target, float amount, DamageSource source, CommonConfigs.Mode mode) {
        if (mode == CommonConfigs.Mode.NONE || amount == 0) return;
        if (target.level().isClientSide() || target instanceof TargetDummyEntity) return;
        DamageNumbers.onNumber(target, amount, source, null);
    }
}
