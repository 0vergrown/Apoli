package dev.overgrown.apoli.compat.replay.mixin;

import dev.overgrown.apoli.compat.replay.ReplayTicks;
import dev.overgrown.apoli.compat.replay.ReplayViewer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.playback.ReplayServer", remap = false)
public abstract class ReplayServerMixin implements ReplayTicks {

    @Shadow
    private int currentTick;

    @Shadow
    private volatile int targetTick;

    @Shadow
    @Final
    private List<? extends ServerPlayer> replayViewers;

    @Override
    public int apoli$tick() {
        return this.currentTick;
    }

    @Override
    public int apoli$ticksAhead() {
        return Math.max(0, this.targetTick - this.currentTick);
    }

    @Inject(method = "handleActions()V", at = @At("RETURN"))
    private void apoli$tellTheTick(CallbackInfo ci) {
        for (ServerPlayer viewer : this.replayViewers) ((ReplayViewer) viewer.connection).apoli$tellTheTick();
    }
}
