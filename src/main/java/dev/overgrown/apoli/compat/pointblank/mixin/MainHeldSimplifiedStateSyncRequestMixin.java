package dev.overgrown.apoli.compat.pointblank.mixin;

import com.vicmatskiv.pointblank.NetworkService;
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

    @Inject(method = "handleEnqueued", at = @At("HEAD"))
    private void apoli$reloadState(NetworkService.MessageContext ctx, CallbackInfo ci) {
        if (stateId == null || !(ctx.getSender() instanceof ServerPlayer player)) return;
        PointBlankReloads.onState(player, stateId, simplifiedState == GunClientState.FireState.RELOAD);
    }
}
