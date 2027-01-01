package dev.overgrown.apoli.data;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.scale.ScaleTypes;
import dev.overgrown.apoli.scale.Scales;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class EntityLimbs extends LimbBoxes {
    public static final TagKey<EntityType<?>> HUMANOID = TagKey.create(Registries.ENTITY_TYPE, Apoli.id("humanoid"));

    private static final int STRIDE = PoseMath.STRIDE;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final float HUMAN_HEIGHT = 2.0F;
    private static final float CLOSE_ENOUGH = 0.05F;
    private static final float HIPS = 0.5F;
    private static final float NECK = 0.88F;
    private static final float WIDE = 8.0F;
    private static final float TALL = 32.0F;
    private static final float SIDES = 0.8F;

    private enum Kind {
        HUMAN, MEASURED, HITBOX
    }

    private static final EntityLimbs HUMAN = human();
    private static final EntityLimbs HITBOX = hitbox();

    private final Kind kind;
    private final float headYaw;
    private final float headPitch;
    private final float[] rest;

    private EntityLimbs(int slots, Kind kind, float headYaw, float headPitch) {
        super(slots);
        this.kind = kind;
        this.headYaw = headYaw;
        this.headPitch = headPitch;
        this.poses = new float[slots * STRIDE];
        for (int at = 0; at < poses.length; at += STRIDE) PoseMath.reset(poses, at);
        this.rest = poses;
    }

    private EntityLimbs(EntityLimbs shape, float[] poses) {
        super(shape, poses);
        this.rest = shape.poses;
        this.kind = shape.kind;
        this.headYaw = shape.headYaw;
        this.headPitch = shape.headPitch;
    }

    public static EntityLimbs of(Entity entity) {
        if (entity instanceof Player || entity.getType().is(HUMANOID)) return HUMAN;
        if (entity instanceof LivingEntity living && !living.isSleeping()) {
            EntityLimbs own = MobLimbs.of(living);
            if (own != null) return own;
        }
        return HITBOX;
    }

    static EntityLimbs measured(float[][][] limbs, boolean lying, float headYaw, float headPitch) {
        int slots = COUNT;
        for (float[][] parts : limbs) slots += parts.length > 1 ? parts.length : 0;
        EntityLimbs shape = new EntityLimbs(slots, Kind.MEASURED, headYaw, headPitch);
        int next = COUNT;
        for (int limb = 0; limb < COUNT; limb++) {
            float[][] parts = limbs[limb];
            shape.parts[limb] = parts.length;
            if (parts.length == 1) shape.place(limb, parts[0]);
            if (parts.length < 2) continue;
            shape.single[limb] = next;
            for (float[] part : parts) shape.place(next++, part);
            shape.unite(limb, shape.single[limb], parts.length);
        }
        shape.prone = lying;
        shape.lying = lying && Math.abs(Mth.cos(shape.poses[HumanoidPose.BODY * STRIDE + PoseMath.X_ROT])) >= 0.5F;
        shape.reachWithFrontLeg(HumanoidPose.RIGHT_ARM, HumanoidPose.RIGHT_LEG);
        shape.reachWithFrontLeg(HumanoidPose.LEFT_ARM, HumanoidPose.LEFT_LEG);
        return shape;
    }

    private static EntityLimbs human() {
        EntityLimbs shape = new EntityLimbs(COUNT, Kind.HUMAN, 0.0F, 0.0F);
        shape.upright = true;
        for (int limb = 0; limb < COUNT; limb++) {
            shape.parts[limb] = 1;
            for (int axis = 0; axis < 3; axis++) {
                shape.boxes[limb * BOX + axis] = HumanoidPose.boxMin(limb, axis);
                shape.boxes[limb * BOX + 3 + axis] = HumanoidPose.boxMax(limb, axis);
            }
        }
        return shape;
    }

    private static EntityLimbs hitbox() {
        EntityLimbs shape = new EntityLimbs(COUNT, Kind.HITBOX, 0.0F, 0.0F);
        shape.upright = true;
        float hips = HumanoidPose.LEG_LENGTH * 2.0F - HIPS * TALL;
        float neck = HumanoidPose.LEG_LENGTH * 2.0F - NECK * TALL;
        float top = HumanoidPose.LEG_LENGTH * 2.0F - TALL;
        float sides = SIDES * WIDE;
        for (int limb = 0; limb < COUNT; limb++) {
            boolean arm = limb == HumanoidPose.RIGHT_ARM || limb == HumanoidPose.LEFT_ARM;
            boolean leg = limb >= HumanoidPose.RIGHT_LEG;
            boolean right = limb == HumanoidPose.RIGHT_ARM || limb == HumanoidPose.RIGHT_LEG;
            float inner = arm ? sides : leg ? 0.0F : -(limb == HumanoidPose.HEAD ? WIDE : sides);
            float outer = limb == HumanoidPose.BODY ? sides : WIDE;
            float from = leg ? hips : limb == HumanoidPose.HEAD ? top : neck;
            float to = leg ? HumanoidPose.LEG_LENGTH * 2.0F : limb == HumanoidPose.HEAD ? neck : hips;
            shape.parts[limb] = 1;
            float x = (arm || leg ? (inner + outer) * 0.5F : 0.0F) * (right ? -1.0F : 1.0F);
            float y = leg ? hips : neck;
            shape.place(limb, new float[]{(right ? -outer : inner) - x, from - y, -WIDE,
                (right ? -inner : outer) - x, to - y, WIDE, x, y, 0.0F});
        }
        return shape;
    }

    private void place(int slot, float[] part) {
        System.arraycopy(part, 0, boxes, slot * BOX, BOX);
        System.arraycopy(part, BOX, poses, slot * STRIDE, 3);
        for (int i = BOX + 3; i < part.length; i++) poses[slot * STRIDE + i - BOX] = part[i] * DEG_TO_RAD;
    }

    private void unite(int slot, int first, int count) {
        double[] corner = new double[3];
        int box = slot * BOX;
        int pose = slot * STRIDE;
        for (int axis = 0; axis < 3; axis++) {
            boxes[box + axis] = Float.POSITIVE_INFINITY;
            boxes[box + 3 + axis] = Float.NEGATIVE_INFINITY;
            for (int i = first; i < first + count; i++) poses[pose + axis] += poses[i * STRIDE + axis] / count;
        }
        for (int i = first; i < first + count; i++) {
            for (int at = 0; at < 8; at++) {
                PoseMath.localToParent(poses, i * STRIDE, boxes[i * BOX + (at & 1) * 3],
                    boxes[i * BOX + 1 + (at >> 1 & 1) * 3], boxes[i * BOX + 2 + (at >> 2) * 3], corner);
                for (int axis = 0; axis < 3; axis++) {
                    float reach = (float) corner[axis] - poses[pose + axis];
                    boxes[box + axis] = Math.min(boxes[box + axis], reach);
                    boxes[box + 3 + axis] = Math.max(boxes[box + 3 + axis], reach);
                }
            }
        }
    }

    private void reachWithFrontLeg(int arm, int leg) {
        if (parts[arm] > 0 || single[leg] < 0) return;
        int front = single[leg];
        for (int slot = front + 1; slot < single[leg] + parts[leg]; slot++) {
            if (leads(poses[slot * STRIDE + PoseMath.X], poses[slot * STRIDE + PoseMath.Z], poses[front * STRIDE + PoseMath.X],
                poses[front * STRIDE + PoseMath.Z], arm == HumanoidPose.RIGHT_ARM)) front = slot;
        }
        parts[arm] = 1;
        single[arm] = front;
    }

    public boolean isHuman() {
        return kind == Kind.HUMAN;
    }

    public EntityLimbs posed(Entity entity) {
        if (isHuman()) return new EntityLimbs(this, HumanoidPose.of(entity).poses());
        return posed(entity, HumanoidPose.TIMELINE, entity.tickCount, 1.0F);
    }

    public EntityLimbs posed(Entity entity, ModelPartTimeline timeline, double now, float partialTick) {
        if (isHuman()) return new EntityLimbs(this, HumanoidPose.of(entity, timeline, now, partialTick).poses());
        EntityLimbs posed = new EntityLimbs(this, poses.clone());
        if (kind == Kind.MEASURED && entity instanceof LivingEntity living) {
            posed.turnHead(living, partialTick);
            posed.applyPowers(living, timeline.update(living, now));
        }
        return posed;
    }

    public float[] poses() {
        return poses;
    }

    public float[] turned(int limb) {
        float[] turn = new float[STRIDE];
        int at = (parts[limb] > 0 ? pivotSlot(limb) : HumanoidPose.BODY) * STRIDE;
        if (isHuman()) System.arraycopy(poses, at, turn, 0, STRIDE);
        else PoseMath.turnSince(rest, at, poses, at, turn, 0, new double[PoseMath.MATRICES]);
        return turn;
    }

    public int firstSlot(int limb) {
        return single[limb] >= 0 ? single[limb] : limb;
    }

    public int slotCount(int limb) {
        if (single[limb] < 0) return parts[limb];
        return parts[limb] == 1 ? 0 : parts[limb];
    }

    public double across(Entity entity, float partialTick) {
        if (kind == Kind.HITBOX) return entity.getBbWidth();
        return size(entity) * Scales.appliedIfScaled(entity, ScaleTypes.MODEL_WIDTH, partialTick);
    }

    public double up(Entity entity, float partialTick) {
        if (kind == Kind.HITBOX) return entity.getBbHeight() * 16.0 / TALL;
        return size(entity) * Scales.appliedIfScaled(entity, ScaleTypes.MODEL_HEIGHT, partialTick);
    }

    public double sinks(Entity entity) {
        if (kind != Kind.MEASURED) return 0.0;
        Pose pose = entity.getPose();
        if (pose != Pose.SITTING && pose != Pose.DIGGING && pose != Pose.EMERGING) return 0.0;
        return Math.max(0.0, entity.getType().getHeight() * size(entity) - entity.getBbHeight());
    }

    private double size(Entity entity) {
        if (!(entity instanceof LivingEntity living)) return 1.0;
        double size = living.getScale() * living.getAgeScale();
        if (living instanceof Player) return size;
        if (living instanceof Slime slime) return size * slime.getSize();
        if (living instanceof Phantom phantom) return size * (1.0 + 0.15 * phantom.getPhantomSize());
        if (living instanceof Pufferfish fish) return size * (1.0 + fish.getPuffState());
        if (kind == Kind.MEASURED) return size;
        float known = MobLimbs.sizeOf(entity.getType());
        if (known > 0.0F) return size * known;
        double height = entity.getType().getHeight() / HUMAN_HEIGHT;
        return Math.abs(height - 1.0) < CLOSE_ENOUGH ? size : size * height;
    }

    private void turnHead(LivingEntity entity, float partialTick) {
        float yaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot)
            - Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot)) * DEG_TO_RAD * headYaw;
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) * DEG_TO_RAD * headPitch;
        int limb = parts[HumanoidPose.HEAD] > 0 ? HumanoidPose.HEAD : HumanoidPose.BODY;
        turnHead(limb, yaw, pitch);
        if (single[limb] < 0) return;
        for (int i = 0; i < parts[limb]; i++) turnHead(single[limb] + i, yaw, pitch);
    }

    private void turnHead(int slot, float yaw, float pitch) {
        int at = slot * STRIDE;
        float x = poses[at + PoseMath.X];
        float y = poses[at + PoseMath.Y];
        float z = poses[at + PoseMath.Z];
        PoseMath.rotateAbout(poses, at, x, y, z, PoseMath.AXIS_X, pitch);
        PoseMath.rotateAbout(poses, at, x, y, z, PoseMath.AXIS_Y, yaw);
    }

    private void applyPowers(LivingEntity entity, List<ModelPartTimeline.Slot> slots) {
        if (slots.isEmpty()) return;
        double[] scratch = new double[3];
        float[] pivot = new float[3];
        for (int i = 0; i < slots.size(); i++) {
            ModelPartTimeline.Slot slot = slots.get(i);
            float weight = slot.weight();
            ModelPartTransformation transformation = slot.transformation();
            if (weight <= 0.0F || !slot.rendersIn(false) || !PoseMath.isSpatial(transformation.type())
                || transformation.type() == ModelPartTransformation.Type.REACH) continue;
            BodyPart part = transformation.bodyPart();
            boolean group = part.isGroup();
            if (!group && HumanoidPose.indexOf(part) < 0) continue;
            if (group) HumanoidPose.groupPivot(part, transformation, this, scratch, pivot);
            for (int limb = 0; limb < COUNT; limb++) {
                if ((part.limbs() & 1 << limb) == 0 || parts[limb] == 0) continue;
                edit(limb, transformation, slot.value(), weight, group ? pivot : null);
                if (single[limb] < 0 || parts[limb] == 1) continue;
                for (int at = 0; at < parts[limb]; at++) {
                    edit(single[limb] + at, transformation, slot.value(), weight, group ? pivot : null);
                }
            }
        }
    }

    private void edit(int slot, ModelPartTransformation transformation, float value, float weight,
                      @Nullable float[] pivot) {
        if (pivot == null) {
            HumanoidPose.apply(poses, slot * STRIDE, transformation, value, weight);
            return;
        }
        PoseMath.applyGroup(transformation.type(), poses, slot * STRIDE, value, weight, transformation.overrideAnimation(),
            pivot[0], pivot[1], pivot[2]);
    }
}
