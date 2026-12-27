package dev.overgrown.apoli.compat.pointblank.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.vicmatskiv.pointblank.client.GunClientState;
import com.vicmatskiv.pointblank.network.GunStateRequestPacket;
import com.vicmatskiv.pointblank.network.MainHeldSimplifiedStateSyncRequest;
import dev.overgrown.apoli.compat.pointblank.PointBlankReloads;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MainHeldSimplifiedStateSyncRequest.class)
public abstract class MainHeldSimplifiedStateSyncRequestMixin extends GunStateRequestPacket {

    @Shadow private GunClientState.FireState simplifiedState;

    @Inject(method = "handleEnqueued", at = @At(value = "INVOKE",
        target = "Lcom/vicmatskiv/pointblank/util/MiscUtil;getLevel(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/level/Level;"))
    private void apoli$reloadState(CallbackInfo ci, @Local(ordinal = 0) ServerPlayer player) {
        if (stateId == null || player == null) return;
        PointBlankReloads.onState(player, stateId, simplifiedState == GunClientState.FireState.RELOAD);
    }
}
