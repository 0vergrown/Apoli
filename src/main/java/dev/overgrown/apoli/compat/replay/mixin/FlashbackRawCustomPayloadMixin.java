package dev.overgrown.apoli.compat.replay.mixin;

import dev.overgrown.apoli.compat.replay.RecordedPayload;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.nio.charset.StandardCharsets;

@Pseudo
@Mixin(targets = "com.moulberry.flashback.packet.FlashbackRawCustomPayload", remap = false)
public abstract class FlashbackRawCustomPayloadMixin implements RecordedPayload {

    @Unique
    private static final byte[][] APOLI$OWN = {
        "apoli:".getBytes(StandardCharsets.UTF_8), "origins:".getBytes(StandardCharsets.UTF_8)};

    @Shadow
    @Final
    private byte[] packetBytes;

    @Unique
    private Object apoli$viewer;

    @Override
    public boolean apoli$repeatsFor(Object viewer) {
        if (this.apoli$viewer != viewer) {
            this.apoli$viewer = viewer;
            return false;
        }
        for (byte[] namespace : APOLI$OWN) {
            if (apoli$startsWith(namespace)) return true;
        }
        return false;
    }

    @Unique
    private boolean apoli$startsWith(byte[] namespace) {
        byte[] bytes = this.packetBytes;
        int start = 0;
        while (start < bytes.length && bytes[start] < 0) start++;
        start++;
        if (bytes.length < start + namespace.length) return false;
        for (int i = 0; i < namespace.length; i++) {
            if (bytes[start + i] != namespace[i]) return false;
        }
        return true;
    }
}
