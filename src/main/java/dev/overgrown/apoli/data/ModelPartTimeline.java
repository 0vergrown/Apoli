package dev.overgrown.apoli.data;

import dev.overgrown.apoli.access.ModelPartStates;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.builtin.ModifyModelPartsPower;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class ModelPartTimeline {

    public static final int DRAWN = 0;
    public static final int SIMULATED = 1;

    private final int timeline;
    private double unseen;

    public ModelPartTimeline(int timeline) {
        this.timeline = timeline;
    }

    public void follow(double unseen) {
        this.unseen = unseen;
    }

    public void forget(LivingEntity entity) {
        ((ModelPartStates) entity).apoli$modelPartState(this.timeline, null);
    }

    public void skip(LivingEntity entity, double ticks) {
        State state = ((ModelPartStates) entity).apoli$modelPartState(this.timeline);
        if (state == null) return;
        state.age(ticks);
        List<Slot> slots = state.slots;
        for (int i = 0; i < slots.size(); i++) slots.get(i).weight = weight(slots.get(i), state.lastSample);
        state.skipped = true;
    }

    public List<Slot> update(@Nullable LivingEntity entity, double now) {
        State state = entity == null ? null : sample(entity, now);
        return state == null ? List.of() : state.slots;
    }

    public int attachments(@Nullable LivingEntity entity, double now) {
        State state = entity == null ? null : sample(entity, now);
        return state == null ? 0 : state.attachments;
    }

    @Nullable
    private State sample(LivingEntity entity, double now) {
        State state = ((ModelPartStates) entity).apoli$modelPartState(this.timeline);
        if (state == null) {
            if (!ModifyModelPartsPower.has(entity)) return null;
            state = new State();
            ((ModelPartStates) entity).apoli$modelPartState(this.timeline, state);
        } else if (state.lastSample == now && !state.skipped) {
            return state;
        } else if (state.lastSample - now > 1.0) {
            state.age(state.lastSample - now);
        }
        state.lastSample = now;
        state.skipped = false;
        state.changed = now - this.unseen;
        state.poseMask = 0;

        List<Slot> slots = state.slots;
        for (int i = 0; i < slots.size(); i++) slots.get(i).seen = false;

        PowerLookup.forEach(entity, ModifyModelPartsPower.CANONICAL, ModifyModelPartsPower.Config.class, state);

        for (int i = slots.size() - 1; i >= 0; i--) {
            Slot slot = slots.get(i);
            if (!slot.seen && slot.active) {
                slot.active = false;
                slot.since = state.changed;
                slot.weightAtEdge = slot.weight;
            }
            float weight = weight(slot, now);
            if (!slot.active && weight <= 0.0F) {
                slots.remove(i);
                continue;
            }
            slot.weight = weight;
            float elapsed = elapsed(slot.startedAt, now);
            slot.value = slot.transformation.sample(elapsed, entity);
            if (slot.transformation.type() == ModelPartTransformation.Type.REACH) {
                slot.hasTarget = slot.transformation.sampleTarget(elapsed, entity, slot.target);
            }
        }
        int attachments = 0;
        for (int i = 0; i < slots.size(); i++) attachments |= slots.get(i).transformation.bodyPart().attachments();
        state.attachments = attachments;
        if (slots.isEmpty() && state.poseMask == 0 && !ModifyModelPartsPower.has(entity)) {
            ((ModelPartStates) entity).apoli$modelPartState(this.timeline, null);
        }
        return state;
    }

    public boolean overridesPose(@Nullable LivingEntity entity, double now) {
        State state = entity == null ? null : sample(entity, now);
        return state != null && ModifyModelPartsPower.masked(state.poseMask, entity.getPose());
    }

    private static float elapsed(double since, double now) {
        return (float) Math.max(0.0, now - since);
    }

    private static float weight(Slot slot, double now) {
        ModelPartTransformation transformation = slot.transformation;
        float elapsed = elapsed(slot.since, now);
        if (slot.active) {
            float duration = transformation.duration();
            if (duration <= 0.0F || elapsed >= duration) return 1.0F;
            float eased = transformation.easing().apply(elapsed / duration);
            return slot.weightAtEdge + (1.0F - slot.weightAtEdge) * eased;
        }
        float duration = transformation.fadeOutDuration();
        if (duration <= 0.0F || elapsed >= duration) return 0.0F;
        return slot.weightAtEdge * (1.0F - transformation.easing().apply(elapsed / duration));
    }

    public static final class Slot {
        private final ModelPartTransformation transformation;
        private int perspectiveMask;
        private boolean seen;
        private boolean active;
        private double since;
        private double startedAt;
        private float weightAtEdge;
        private float weight;
        private float value;
        private final float[] target = new float[3];
        private boolean hasTarget;

        private Slot(ModelPartTransformation transformation) {
            this.transformation = transformation;
        }

        public ModelPartTransformation transformation() {
            return transformation;
        }

        public float weight() {
            return weight;
        }

        public float value() {
            return value;
        }

        public boolean hasTarget() {
            return hasTarget;
        }

        public float targetX() {
            return target[0];
        }

        public float targetY() {
            return target[1];
        }

        public float targetZ() {
            return target[2];
        }

        public boolean rendersIn(boolean firstPerson) {
            return Perspective.masked(perspectiveMask, firstPerson);
        }
    }

    public static final class State implements Consumer<ModifyModelPartsPower.Config> {
        private final List<Slot> slots = new ArrayList<>(4);
        private double lastSample = Double.NaN;
        private boolean skipped;
        private double changed;
        private int poseMask;
        private int attachments;

        private void age(double ticks) {
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                slot.since -= ticks;
                slot.startedAt -= ticks;
            }
        }

        @Override
        public void accept(ModifyModelPartsPower.Config config) {
            poseMask |= config.overridePoseMask();
            List<ModelPartTransformation> transformations = config.transformations();
            for (int i = 0; i < transformations.size(); i++) mark(transformations.get(i), config.perspectiveMask());
        }

        private void mark(ModelPartTransformation transformation, int inheritedMask) {
            int mask = transformation.perspectiveMask();
            if (mask == Perspective.MASK_INHERIT) mask = inheritedMask;
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (slot.transformation == transformation) {
                    slot.seen = true;
                    slot.perspectiveMask = mask;
                    if (!slot.active) {
                        slot.active = true;
                        slot.since = changed;
                        slot.startedAt = changed;
                        slot.weightAtEdge = slot.weight;
                    }
                    return;
                }
            }
            Slot slot = new Slot(transformation);
            slot.perspectiveMask = mask;
            slot.seen = true;
            slot.active = true;
            slot.since = changed;
            slot.startedAt = changed;
            slots.add(slot);
        }
    }
}
