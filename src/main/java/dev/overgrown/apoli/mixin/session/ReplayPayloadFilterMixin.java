package dev.overgrown.apoli.mixin.session;

import dev.overgrown.apoli.compat.replay.Replays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, priority = 500)
@Environment(EnvType.CLIENT)
public abstract class ReplayPayloadFilterMixin {

    @Shadow
    @Final
    private Connection connection;

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/game/ClientboundCustomPayloadPacket;)V",
        at = @At("HEAD"), cancellable = true)
    private void apoli$leaveTheViewerAlone(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        if (Replays.ignores(this.connection, packet.getIdentifier())) ci.cancel();
    }
}
