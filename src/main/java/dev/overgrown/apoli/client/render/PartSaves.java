package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.data.PoseMath;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.geom.ModelPart;

import java.util.Arrays;

@OnlyIn(Dist.CLIENT)
final class PartSaves {
    private static final int VISIBLE = 1;
    private static final int SKIPPED = 2;
    private static final int SKIPS = 4;

    private ModelPart[] parts = new ModelPart[8];
    private float[] poses = new float[8 * PoseMath.STRIDE];
    private byte[] states = new byte[8];
    private int count;
    private boolean skipping;

    int keep(ModelPart part) {
        for (int i = 0; i < count; i++) {
            if (parts[i] == part) return i;
        }
        if (count == parts.length) {
            parts = Arrays.copyOf(parts, count * 2);
            poses = Arrays.copyOf(poses, count * 2 * PoseMath.STRIDE);
            states = Arrays.copyOf(states, count * 2);
        }
        parts[count] = part;
        ModelPartLookup.read(part, poses, count * PoseMath.STRIDE);
        states[count] = (byte) ((part.visible ? VISIBLE : 0) | (part.skipDraw ? SKIPPED : 0));
        return count++;
    }

    float[] poses() {
        return poses;
    }

    int size() {
        return count;
    }

    ModelPart part(int at) {
        return parts[at];
    }

    void skip(int at) {
        states[at] |= SKIPS;
        parts[at].skipDraw = true;
        skipping = true;
    }

    void unskip(int at) {
        states[at] &= ~SKIPS;
        parts[at].skipDraw = (states[at] & SKIPPED) != 0;
    }

    void unhide(int at) {
        parts[at].visible = (states[at] & VISIBLE) != 0;
    }

    void skipAgain() {
        if (!skipping) return;
        for (int i = 0; i < count; i++) {
            if ((states[i] & SKIPS) != 0) parts[i].skipDraw = true;
        }
    }

    boolean moved(int at) {
        return !ModelPartLookup.posedLike(parts[at], poses, at * PoseMath.STRIDE);
    }

    void restore() {
        for (int i = count - 1; i >= 0; i--) {
            ModelPart part = parts[i];
            ModelPartLookup.write(poses, i * PoseMath.STRIDE, part);
            part.visible = (states[i] & VISIBLE) != 0;
            part.skipDraw = (states[i] & SKIPPED) != 0;
            parts[i] = null;
        }
        count = 0;
        skipping = false;
    }
}
