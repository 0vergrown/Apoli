package dev.overgrown.apoli.mixin.session;

import dev.overgrown.apoli.compat.replay.Replays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientCommonPacketListenerImpl.class, priority = 500)
@Environment(EnvType.CLIENT)
public abstract class ReplayPayloadFilterMixin {

    @Shadow
    @Final
    protected Connection connection;

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V",
        at = @At("HEAD"), cancellable = true)
    private void apoli$receiveRecorded(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        if (Replays.ignores(this.connection, packet.payload().type().id()) || Replays.takes(packet.payload())) ci.cancel();
    }
}
