package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.client.model.BedrockAnimation;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

public final class AnimationPose {
    public static final int STRIDE = 9;

    static final int POSITION = 0;
    static final int ROTATION = 1;
    static final int SCALE = 2;

    private static final int CHANNELS = 3;
    private static final int ABSENT = -1;
    private static final BedrockAnimation.Bone[] NONE = new BedrockAnimation.Bone[0];

    private BedrockAnimation.Bone[] bones = NONE;
    private BedrockAnimation.Bone[] own = NONE;
    private int size;
    private float[] values = new float[STRIDE * 16];
    private float[] weights = new float[CHANNELS * 16];
    @Nullable
    private Object2IntOpenHashMap<String> slots;

    BedrockAnimation.Bone bone(int index) {
        return this.bones[index];
    }

    int size() {
        return this.size;
    }

    float[] values() {
        return this.values;
    }

    boolean moves(int bone, int channel) {
        return this.weights[bone * CHANNELS + channel] > 0.0F;
    }

    void clear() {
        this.bones = NONE;
        this.size = 0;
        if (this.slots != null) this.slots.clear();
    }

    public void sample(BedrockAnimation clip, float time, @Nullable Entity subject) {
        this.bones = clip.bones();
        this.size = this.bones.length;
        reserve(this.size);
        for (int i = 0; i < this.size; i++) {
            BedrockAnimation.Bone bone = this.bones[i];
            channel(bone.position, i * CHANNELS + POSITION, time, subject);
            channel(bone.rotation, i * CHANNELS + ROTATION, time, subject);
            channel(bone.scale, i * CHANNELS + SCALE, time, subject);
        }
    }

    private void channel(@Nullable BedrockAnimation.Track track, int slot, float time, @Nullable Entity subject) {
        if (track == null) {
            this.weights[slot] = 0.0F;
            return;
        }
        this.weights[slot] = 1.0F;
        track.sample(time, subject, this.values, slot * CHANNELS);
    }

    void blend(Blend blend, float progress) {
        this.bones = blend.bones;
        this.size = this.bones.length;
        reserve(this.size);
        mix(blend.from, blend.to, progress, this.values, this.size * STRIDE);
        mix(blend.fromWeights, blend.toWeights, progress, this.weights, this.size * CHANNELS);
    }

    void layer(AnimationPose above, boolean additive) {
        if (this.slots == null) {
            this.slots = new Object2IntOpenHashMap<>();
            this.slots.defaultReturnValue(ABSENT);
        }
        for (int i = 0; i < above.size; i++) {
            int slot = slot(above.bones[i]);
            for (int channel = 0; channel < CHANNELS; channel++) {
                float weight = above.weights[i * CHANNELS + channel];
                if (weight <= 0.0F) continue;
                merge(above.values, i * STRIDE + channel * CHANNELS, slot * STRIDE + channel * CHANNELS,
                    channel == SCALE, additive, 1.0F - weight);
                this.weights[slot * CHANNELS + channel] = 1.0F;
            }
        }
    }

    private void merge(float[] above, int from, int to, boolean scale, boolean additive, float kept) {
        for (int axis = 0; axis < CHANNELS; axis++) {
            float below = this.values[to + axis];
            float value = above[from + axis];
            if (scale) {
                this.values[to + axis] = additive ? below * value : value + (below - 1.0F) * kept;
            } else {
                this.values[to + axis] = value + (additive ? below : below * kept);
            }
        }
    }

    private int slot(BedrockAnimation.Bone bone) {
        int slot = this.slots.getInt(bone.name);
        if (slot != ABSENT) return slot;
        slot = this.size++;
        this.slots.put(bone.name, slot);
        if (this.own.length <= slot) this.own = Arrays.copyOf(this.own, Math.max(16, slot * 2));
        this.own[slot] = bone;
        this.bones = this.own;
        reserve(this.size);
        rest(slot);
        return slot;
    }

    private void reserve(int bones) {
        if (this.values.length >= bones * STRIDE) return;
        int room = Math.max(bones, this.values.length / STRIDE * 2);
        this.values = Arrays.copyOf(this.values, room * STRIDE);
        this.weights = Arrays.copyOf(this.weights, room * CHANNELS);
    }

    private void rest(int bone) {
        int at = bone * STRIDE;
        int scale = at + SCALE * CHANNELS;
        Arrays.fill(this.values, at, scale, 0.0F);
        Arrays.fill(this.values, scale, at + STRIDE, 1.0F);
        Arrays.fill(this.weights, bone * CHANNELS, (bone + 1) * CHANNELS, 0.0F);
    }

    private static void mix(float[] from, float[] to, float progress, float[] out, int count) {
        for (int i = 0; i < count; i++) {
            out[i] = from[i] + (to[i] - from[i]) * progress;
        }
    }

    record Blend(BedrockAnimation.Bone[] bones, float[] from, float[] fromWeights,
                 float[] to, float[] toWeights, float ticks) {

        static Blend between(AnimationPose from, AnimationPose to, float ticks) {
            AnimationPose union = new AnimationPose();
            union.layer(from, false);
            union.layer(to, false);
            BedrockAnimation.Bone[] bones = Arrays.copyOf(union.bones, union.size);
            float[] first = new float[bones.length * STRIDE];
            float[] firstWeights = new float[bones.length * CHANNELS];
            float[] last = new float[first.length];
            float[] lastWeights = new float[firstWeights.length];
            arrange(from, union, first, firstWeights);
            arrange(to, union, last, lastWeights);
            return new Blend(bones, first, firstWeights, last, lastWeights, ticks);
        }

        static Blend hold(AnimationPose pose, float ticks) {
            return between(pose, pose, ticks);
        }

        private static void arrange(AnimationPose pose, AnimationPose union, float[] values, float[] weights) {
            for (int at = SCALE * CHANNELS; at < values.length; at += STRIDE) {
                Arrays.fill(values, at, at + CHANNELS, 1.0F);
            }
            for (int i = 0; i < pose.size * CHANNELS; i++) {
                if (pose.weights[i] <= 0.0F) continue;
                int slot = union.slots.getInt(pose.bones[i / CHANNELS].name) * CHANNELS + i % CHANNELS;
                weights[slot] = pose.weights[i];
                System.arraycopy(pose.values, i * CHANNELS, values, slot * CHANNELS, CHANNELS);
            }
        }
    }
}
