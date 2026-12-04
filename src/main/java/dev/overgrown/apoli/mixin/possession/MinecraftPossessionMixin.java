package dev.overgrown.apoli.mixin.possession;

import dev.overgrown.apoli.client.possession.ClientPossession;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
@Environment(EnvType.CLIENT)
public abstract class MinecraftPossessionMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void apoli$watcherCannotAttack(CallbackInfoReturnable<Boolean> cir) {
        if (ClientPossession.watching()) cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void apoli$watcherCannotMine(boolean attacking, CallbackInfo ci) {
        if (attacking && ClientPossession.watching()) ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void apoli$watcherCannotUse(CallbackInfo ci) {
        if (ClientPossession.watching()) ci.cancel();
    }

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void apoli$watcherCannotPick(CallbackInfo ci) {
        if (ClientPossession.watching()) ci.cancel();
    }
}
