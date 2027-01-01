package dev.overgrown.apoli.compat.replay.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.compat.replay.PacketTimes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.replaymod.replay.FullReplaySender", remap = false)
@OnlyIn(Dist.CLIENT)
public abstract class FullReplaySenderMixin {

    @Inject(method = {"jumpToTime(I)V", "doSendPacketsTill(I)V"}, at = @At("HEAD"))
    private void apoli$aim(int millis, CallbackInfo ci) {
        PacketTimes.aim(millis);
    }

    @ModifyExpressionValue(method = "doSendPacketsTill(I)V", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lcom/replaymod/replay/FullReplaySender$PacketData;timestamp:I"))
    private int apoli$tellTheTime(int millis) {
        PacketTimes.sendAtOnce(millis);
        return millis;
    }
}
