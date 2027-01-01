package dev.overgrown.apoli.mixin.session;

import dev.overgrown.apoli.compat.replay.ReplayProgress;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
@OnlyIn(Dist.CLIENT)
public abstract class ReplayTimeMixin {

    @Inject(method = "setGameTime(J)V", at = @At("HEAD"))
    private void apoli$followTheReplay(long gameTime, CallbackInfo ci) {
        ReplayProgress.time((ClientLevel) (Object) this, gameTime);
    }
}
