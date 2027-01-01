package dev.overgrown.apoli.compat.replay.mixin;

import dev.overgrown.apoli.compat.replay.ReplaySnapshot;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.record.Recorder", remap = false)
@Environment(EnvType.CLIENT)
public abstract class RecorderMixin {

    @Inject(method = "writeCustomSnapshot", at = @At("HEAD"))
    private void apoli$writeState(Consumer<Packet<? super ClientGamePacketListener>> snapshot, CallbackInfo ci) {
        ReplaySnapshot.write(snapshot);
    }
}
