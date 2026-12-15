package dev.overgrown.apoli.mixin.mobai.client;

import dev.overgrown.apoli.mobai.client.PilotClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerPilotMixin {
    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void apoli$aimPilot(CallbackInfo ci) {
        PilotClient.frame();
    }
}
