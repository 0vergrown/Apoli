package dev.overgrown.apoli.client.model;

import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.BodyParts;
import dev.overgrown.apoli.data.ModelAnimation.LoopMode;
import dev.overgrown.apoli.data.expr.ExprNode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public final class BedrockAnimation {

    public enum Loop { ONCE, HOLD, LOOP }

    public static final float ENDLESS = Float.MAX_VALUE;

    private final float length;
    private final Loop loop;
    private final Bone[] bones;
    private final Sound[] sounds;

    public BedrockAnimation(float length, Loop loop, Bone[] bones, Sound[] sounds) {
        this.length = length;
        this.loop = loop;
        this.bones = bones;
        this.sounds = sounds;
    }

    public float length() {
        return this.length;
    }

    public Loop loop(@Nullable LoopMode override) {
        if (override == null) return this.loop;
        return switch (override) {
            case LOOP -> Loop.LOOP;
            case HOLD -> Loop.HOLD;
            case ONCE -> Loop.ONCE;
        };
    }

    public boolean playsOnce(@Nullable LoopMode override) {
        return loop(override) == Loop.ONCE;
    }

    public Bone[] bones() {
        return this.bones;
    }

    public Sound[] sounds() {
        return this.sounds;
    }

    public float timeFor(float elapsed, @Nullable LoopMode override) {
        if (this.length <= 0.0F) return 0.0F;
        return switch (loop(override)) {
            case LOOP -> elapsed % this.length;
            case HOLD -> Math.min(elapsed, this.length);
            case ONCE -> elapsed > this.length ? -1.0F : elapsed;
        };
    }

    public record Sound(float time, ResourceLocation id, float volume, float pitch) {}

    public static final class Bone {
        public final String name;
        public final BodyPart part;
        @Nullable public final Track position;
        @Nullable public final Track rotation;
        @Nullable public final Track scale;

        public Bone(String name, @Nullable Track position, @Nullable Track rotation, @Nullable Track scale) {
            this.name = name;
            this.part = BodyParts.lookupOrCustom(name);
            this.position = position;
            this.rotation = rotation;
            this.scale = scale;
        }
    }

    public static final class Track {
        private static final int SCANNED = 12;

        private final float[] times;
        private final Values pre;
        private final Values post;
        @Nullable private final byte[] easing;
        @Nullable private final float[] easingArg;
        private final boolean computed;

        public Track(float[] times, Values pre, Values post, @Nullable byte[] easing, @Nullable float[] easingArg) {
            this.times = times;
            this.pre = pre;
            this.post = post;
            this.easing = easing;
            this.easingArg = easingArg;
            this.computed = pre.nodes != null || post.nodes != null;
        }

        public float end() {
            return this.times.length == 0 ? 0.0F : this.times[this.times.length - 1];
        }

        public boolean computed() {
            return this.computed;
        }

        public void sample(float time, @Nullable Entity subject, float[] out, int at) {
            float[] times = this.times;
            int last = times.length - 1;
            if (last < 0) return;
            if (time <= times[0]) {
                this.pre.copy(0, subject, time, out, at);
                return;
            }
            if (time >= times[last]) {
                this.post.copy(last * 3, subject, time, out, at);
                return;
            }
            int index = 0;
            if (last <= SCANNED) {
                while (times[index + 1] <= time) index++;
            } else {
                index = search(time, last);
            }
            float span = times[index + 1] - times[index];
            float delta = span <= 0.0F ? 0.0F : (time - times[index]) / span;
            if (this.easing != null || this.computed) {
                shaped(index, last, delta, subject, time, out, at);
                return;
            }
            float[] start = this.post.constants;
            float[] end = this.pre.constants;
            int from = index * 3;
            out[at] = start[from] + (end[from + 3] - start[from]) * delta;
            out[at + 1] = start[from + 1] + (end[from + 4] - start[from + 1]) * delta;
            out[at + 2] = start[from + 2] + (end[from + 5] - start[from + 2]) * delta;
        }

        private void shaped(int index, int last, float delta, @Nullable Entity subject, float time, float[] out, int at) {
            int from = index * 3;
            int to = from + 3;
            BedrockEasing mode = this.easing == null ? BedrockEasing.LINEAR : BedrockEasing.byIndex(this.easing[index + 1]);
            if (mode == BedrockEasing.CATMULLROM) {
                int before = index > 0 ? from - 3 : from;
                int after = index + 2 <= last ? to + 3 : to;
                for (int axis = 0; axis < 3; axis++) {
                    out[at + axis] = spline(delta,
                        this.post.at(before + axis, subject, time),
                        this.post.at(from + axis, subject, time),
                        this.pre.at(to + axis, subject, time),
                        this.pre.at(after + axis, subject, time));
                }
                return;
            }
            float eased = this.easing == null ? delta : mode.ease(delta, this.easingArg[index + 1]);
            for (int axis = 0; axis < 3; axis++) {
                float start = this.post.at(from + axis, subject, time);
                out[at + axis] = start + (this.pre.at(to + axis, subject, time) - start) * eased;
            }
        }

        private int search(float time, int last) {
            int low = 0;
            int high = last;
            while (high - low > 1) {
                int middle = (low + high) >>> 1;
                if (this.times[middle] <= time) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            return low;
        }

        private static float spline(float delta, float p0, float p1, float p2, float p3) {
            return 0.5F * (2.0F * p1 + (p2 - p0) * delta
                + (2.0F * p0 - 5.0F * p1 + 4.0F * p2 - p3) * delta * delta
                + (3.0F * p1 - p0 - 3.0F * p2 + p3) * delta * delta * delta);
        }
    }

    public static final class Values {
        private final float[] constants;
        @Nullable private final ExprNode[] nodes;

        public Values(float[] constants, @Nullable ExprNode[] nodes) {
            this.constants = constants;
            this.nodes = nodes;
        }

        private void copy(int from, @Nullable Entity subject, float time, float[] out, int at) {
            if (this.nodes == null) {
                out[at] = this.constants[from];
                out[at + 1] = this.constants[from + 1];
                out[at + 2] = this.constants[from + 2];
                return;
            }
            for (int axis = 0; axis < 3; axis++) {
                out[at + axis] = at(from + axis, subject, time);
            }
        }

        private float at(int index, @Nullable Entity subject, float time) {
            ExprNode node = this.nodes == null ? null : this.nodes[index];
            if (node == null) return this.constants[index];
            float value = (float) node.eval(subject, null, subject == null ? null : subject.level(), time);
            return Float.isFinite(value) ? value : 0.0F;
        }
    }
}
