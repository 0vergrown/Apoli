package dev.overgrown.apoli.compat.dummy.mixin;

import dev.overgrown.apoli.compat.dummy.DamageNumbers;
import dev.overgrown.apoli.compat.dummy.DamageTally;
import net.mehvahdjukaar.dummmmmmy.common.TargetDummyEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TargetDummyEntity.class)
public abstract class TargetDummyEntityMixin {
    @Unique private final DamageTally apoli$tally = new DamageTally();

    @Inject(method = "showDamageAndAnimationsToClients", at = @At("HEAD"))
    private void apoli$showPowers(float damage, DamageSource source, CallbackInfo ci) {
        DamageNumbers.onNumber((LivingEntity) (Object) this, damage, source, apoli$tally);
    }

    @Inject(method = "showDpsMessageTo", at = @At("HEAD"))
    private void apoli$sumUpPowers(ServerPlayer player, float duration, float dps, float hps, boolean fightOver, CallbackInfo ci) {
        if (fightOver) DamageNumbers.onFightOver((LivingEntity) (Object) this, player, apoli$tally);
    }
}
