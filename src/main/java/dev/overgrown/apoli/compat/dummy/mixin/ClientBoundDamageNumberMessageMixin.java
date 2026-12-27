package dev.overgrown.apoli.compat.dummy.mixin;

import dev.overgrown.apoli.client.DamageNumberPowers;
import net.mehvahdjukaar.dummmmmmy.network.ClientBoundDamageNumberMessage;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientBoundDamageNumberMessage.class)
public abstract class ClientBoundDamageNumberMessageMixin {

    @Inject(method = "spawnParticle", at = @At("HEAD"))
    private void apoli$beginNumber(Entity entity, int position, CallbackInfo ci) {
        DamageNumberPowers.begin(entity);
    }

    @Inject(method = "spawnParticle", at = @At("RETURN"))
    private void apoli$endNumber(Entity entity, int position, CallbackInfo ci) {
        DamageNumberPowers.end();
    }
}
