package dev.overgrown.apoli.compat.replay.mixin;

import dev.overgrown.apoli.compat.replay.RecordedPayload;
import dev.overgrown.apoli.compat.replay.ReplayServers;
import dev.overgrown.apoli.compat.replay.ReplayTicks;
import dev.overgrown.apoli.compat.replay.ReplayViewer;
import dev.overgrown.apoli.network.payload.ReplayTickS2C;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ReplayViewerSendMixin implements ReplayViewer {

    @Shadow
    @Final
    protected MinecraftServer server;

    @Unique
    private int apoli$toldTick = -1;

    @Shadow
    public abstract void send(Packet<?> packet);

    @Override
    public void apoli$tellTheTick() {
        if (!(this.server instanceof ReplayTicks replay) || replay.apoli$tick() == this.apoli$toldTick) return;
        this.apoli$toldTick = replay.apoli$tick();
        this.send(new ClientboundCustomPayloadPacket(new ReplayTickS2C(this.apoli$toldTick, replay.apoli$ticksAhead())));
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
        at = @At("HEAD"), cancellable = true)
    private void apoli$onlyWhatWasRecorded(Packet<?> packet, @Nullable PacketSendListener listener, CallbackInfo ci) {
        if (!(packet instanceof ClientboundCustomPayloadPacket custom) || !ReplayServers.running()) return;
        if (ReplayServers.withholds(custom.payload(), this)) ci.cancel();
        else if (custom.payload() instanceof RecordedPayload) this.apoli$tellTheTick();
    }
}
