package dev.overgrown.apoli.mixin.sleep;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.entity.sleep.BedlessSleep;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerBedlessSleepMixin {
    @Shadow public ServerPlayer player;

    @ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;isSleeping()Z", ordinal = 0))
    private boolean apoli$driftAsleep(boolean sleeping) {
        return sleeping && !BedlessSleep.active(this.player);
    }
}
