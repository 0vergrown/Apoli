package dev.overgrown.apoli.mixin.effects;

import dev.overgrown.apoli.effects.EffectTracking;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerEntity.class)
public abstract class ServerEntityEffectPairingMixin {
    @Shadow
    @Final
    private Entity entity;

    @Inject(method = "addPairing(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("TAIL"))
    private void apoli$sendTrackedEffects(ServerPlayer viewer, CallbackInfo ci) {
        EffectTracking.sendAll(entity, viewer);
    }
}
