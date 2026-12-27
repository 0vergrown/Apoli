package dev.overgrown.apoli.compat.dummy.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.overgrown.apoli.client.DamageNumberPowers;
import net.mehvahdjukaar.dummmmmmy.client.DamageNumberParticle;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DamageNumberParticle.class)
public abstract class DamageNumberParticleMixin extends Particle {
    @Unique private DamageNumberPowers.Label apoli$label;

    protected DamageNumberParticleMixin(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void apoli$attachPowers(CallbackInfo ci) {
        apoli$label = DamageNumberPowers.current();
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void apoli$drawPowers(VertexConsumer consumer, Camera camera, float partialTick, CallbackInfo ci,
                                  @Local PoseStack pose, @Local MultiBufferSource.BufferSource buffer,
                                  @Local(ordinal = 0) int light) {
        if (apoli$label != null) DamageNumberPowers.draw(apoli$label, pose, buffer, light, age + partialTick);
    }
}
