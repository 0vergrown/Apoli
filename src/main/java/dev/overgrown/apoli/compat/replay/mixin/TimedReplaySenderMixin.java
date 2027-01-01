package dev.overgrown.apoli.compat.replay.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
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
@Mixin(targets = "com.replaymod.replay.FullReplaySender$2", remap = false)
@OnlyIn(Dist.CLIENT)
public abstract class TimedReplaySenderMixin {

    @ModifyExpressionValue(method = "run()V", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lcom/replaymod/replay/FullReplaySender$PacketData;timestamp:I"))
    private int apoli$readTime(int read, @Share("millis") LocalIntRef millis) {
        millis.set(read);
        return read;
    }

    @ModifyExpressionValue(method = "run()V", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lcom/replaymod/replay/FullReplaySender;isHurrying()Z"))
    private boolean apoli$readHurry(boolean read, @Share("hurries") LocalBooleanRef hurries) {
        hurries.set(read);
        return read;
    }

    @Inject(method = "run()V", at = @At(value = "INVOKE",
        target = "Lio/netty/channel/ChannelPipeline;fireChannelRead(Ljava/lang/Object;)Lio/netty/channel/ChannelPipeline;"))
    private void apoli$tellTheTime(CallbackInfo ci, @Share("millis") LocalIntRef millis, @Share("hurries") LocalBooleanRef hurries) {
        PacketTimes.send(millis.get(), hurries.get());
    }
}
