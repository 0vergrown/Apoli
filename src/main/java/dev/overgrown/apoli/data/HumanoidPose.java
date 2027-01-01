package dev.overgrown.apoli.data;

import dev.overgrown.apoli.access.DualSwingHolder;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;

import java.util.Arrays;
import java.util.List;

public final class HumanoidPose {

    public static final int HEAD = 0;
    public static final int BODY = 1;
    public static final int RIGHT_ARM = 2;
    public static final int LEFT_ARM = 3;
    public static final int RIGHT_LEG = 4;
    public static final int LEFT_LEG = 5;
    public static final int PART_COUNT = 6;

    public static final float ARM_LENGTH = 10.0F;
    public static final float LEG_LENGTH = 12.0F;
    private static final float BABY_HEAD = 1.5F;

    private static final int STRIDE = PoseMath.STRIDE;
    private static final int X = PoseMath.X;
    private static final int Y = PoseMath.Y;
    private static final int Z = PoseMath.Z;
    private static final int X_ROT = PoseMath.X_ROT;
    private static final int Y_ROT = PoseMath.Y_ROT;
    private static final int Z_ROT = PoseMath.Z_ROT;
    private static final int X_SCALE = PoseMath.X_SCALE;
    private static final int Y_SCALE = PoseMath.Y_SCALE;
    private static final int Z_SCALE = PoseMath.Z_SCALE;

    private static final float[] BOXES = {
        -4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F,
        -4.0F, 0.0F, -2.0F, 4.0F, 12.0F, 2.0F,
        -3.0F, -2.0F, -2.0F, 1.0F, 10.0F, 2.0F,
        -1.0F, -2.0F, -2.0F, 3.0F, 10.0F, 2.0F,
        -2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F,
        -2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F
    };

    private static final String[] NAMES = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    private static final int POSE_EMPTY = 0;
    private static final int POSE_ITEM = 1;
    private static final int POSE_BLOCK = 2;
    private static final int POSE_BOW = 3;
    private static final int POSE_SPEAR = 4;

    static final ModelPartTimeline TIMELINE = new ModelPartTimeline(ModelPartTimeline.SIMULATED);

    public static final HumanoidPose REST = new HumanoidPose();

    private final float[] parts = new float[PART_COUNT * STRIDE];
    private float[] pivot;
    private double[] scratch;
    private float[] body;
    private double[] matrix;

    private HumanoidPose() {
        rest();
    }

    public static HumanoidPose of(Entity entity) {
        HumanoidPose pose = new HumanoidPose();
        if (entity instanceof LivingEntity living) {
            pose.animate(living, TIMELINE, living.tickCount, 1.0F, living.tickCount);
            pose.applyPowers(living, TIMELINE, living.tickCount, false);
        }
        return pose;
    }

    public static HumanoidPose of(Entity entity, ModelPartTimeline timeline, double now, float partialTick) {
        HumanoidPose pose = new HumanoidPose();
        if (entity instanceof LivingEntity living) {
            pose.animate(living, timeline, now, partialTick, living.tickCount + partialTick);
            pose.applyPowers(living, timeline, now, false);
        }
        return pose;
    }

    public static HumanoidPose firstPersonArms(LivingEntity entity, ModelPartTimeline timeline, double now) {
        HumanoidPose pose = new HumanoidPose();
        pose.bob(RIGHT_ARM, 0.0F, 1.0F);
        pose.bob(LEFT_ARM, 0.0F, -1.0F);
        pose.applyPowers(entity, timeline, now, true);
        return pose;
    }

    public static float boxMin(int limb, int axis) {
        return BOXES[limb * 6 + axis];
    }

    public static float boxMax(int limb, int axis) {
        return BOXES[limb * 6 + 3 + axis];
    }

    public static void restPoint(int limb, float x, float y, float z, float[] out) {
        out[0] = REST.get(limb, X) + x;
        out[1] = REST.get(limb, Y) + y;
        out[2] = REST.get(limb, Z) + z;
    }

    public static String nameOf(int limb) {
        return NAMES[limb];
    }

    public float[] poses() {
        return parts;
    }

    public float x(int part) {
        return parts[part * STRIDE + X];
    }

    public float y(int part) {
        return parts[part * STRIDE + Y];
    }

    public float z(int part) {
        return parts[part * STRIDE + Z];
    }

    public float xRot(int part) {
        return parts[part * STRIDE + X_ROT];
    }

    public float yRot(int part) {
        return parts[part * STRIDE + Y_ROT];
    }

    public float zRot(int part) {
        return parts[part * STRIDE + Z_ROT];
    }

    public float yScale(int part) {
        return parts[part * STRIDE + Y_SCALE];
    }

    private void rest() {
        for (int part = 0; part < PART_COUNT; part++) {
            int base = part * STRIDE;
            parts[base + X_SCALE] = 1.0F;
            parts[base + Y_SCALE] = 1.0F;
            parts[base + Z_SCALE] = 1.0F;
        }
        set(RIGHT_ARM, -5.0F, 2.0F, 0.0F);
        set(LEFT_ARM, 5.0F, 2.0F, 0.0F);
        set(RIGHT_LEG, -1.9F, 12.0F, 0.0F);
        set(LEFT_LEG, 1.9F, 12.0F, 0.0F);
    }

    private void set(int part, float x, float y, float z) {
        int base = part * STRIDE;
        parts[base + X] = x;
        parts[base + Y] = y;
        parts[base + Z] = z;
    }

    private float get(int part, int field) {
        return parts[part * STRIDE + field];
    }

    private void put(int part, int field, float value) {
        parts[part * STRIDE + field] = value;
    }

    private void add(int part, int field, float value) {
        parts[part * STRIDE + field] += value;
    }

    private void animate(LivingEntity entity, ModelPartTimeline timeline, double now, float partialTick,
                         float ageInTicks) {
        boolean overridden = timeline.overridesPose(entity, now);
        Pose forced = overridden ? null : EntityPoses.forced(entity);
        boolean fallFlying = !overridden && EntityPoses.fallFlyingTicks(entity, entity.getFallFlyingTicks()) > 4;
        boolean riding = !overridden && entity.isPassenger();
        boolean crouching = !overridden && entity.isCrouching();
        float swimAmount = overridden ? 0.0F : entity.getSwimAmount(partialTick);
        boolean visuallySwimming = entity.isVisuallySwimming();

        float netHeadYaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot)
            - Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot));
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float attackTime = entity.getAttackAnim(partialTick);

        float limbSwing = 0.0F;
        float limbSwingAmount = 0.0F;
        if (!entity.isPassenger() && entity.isAlive()) {
            limbSwingAmount = Math.min(1.0F, entity.walkAnimation.speed(partialTick));
            limbSwing = entity.walkAnimation.position(partialTick);
            if (entity.isBaby()) limbSwing *= 3.0F;
        }
        if (forced != null && EntityPoses.holdsStill(forced)) limbSwingAmount = 0.0F;

        put(HEAD, Y_ROT, netHeadYaw * DEG_TO_RAD);
        if (fallFlying) {
            put(HEAD, X_ROT, (float) (-Math.PI / 4));
        } else if (swimAmount > 0.0F) {
            put(HEAD, X_ROT, visuallySwimming
                ? rotlerpRad(swimAmount, get(HEAD, X_ROT), (float) (-Math.PI / 4))
                : rotlerpRad(swimAmount, get(HEAD, X_ROT), headPitch * DEG_TO_RAD));
        } else {
            put(HEAD, X_ROT, headPitch * DEG_TO_RAD);
        }

        put(BODY, Y_ROT, 0.0F);
        put(RIGHT_ARM, Z, 0.0F);
        put(RIGHT_ARM, X, -5.0F);
        put(LEFT_ARM, Z, 0.0F);
        put(LEFT_ARM, X, 5.0F);

        float damping = 1.0F;
        if (fallFlying) {
            damping = (float) entity.getDeltaMovement().lengthSqr();
            damping /= 0.2F;
            damping *= damping * damping;
        }
        if (damping < 1.0F) damping = 1.0F;

        put(RIGHT_ARM, X_ROT, Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 2.0F * limbSwingAmount * 0.5F / damping);
        put(LEFT_ARM, X_ROT, Mth.cos(limbSwing * 0.6662F) * 2.0F * limbSwingAmount * 0.5F / damping);
        put(RIGHT_ARM, Z_ROT, 0.0F);
        put(LEFT_ARM, Z_ROT, 0.0F);
        put(RIGHT_LEG, X_ROT, Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount / damping);
        put(LEFT_LEG, X_ROT, Mth.cos(limbSwing * 0.6662F + (float) Math.PI) * 1.4F * limbSwingAmount / damping);
        put(RIGHT_LEG, Y_ROT, 0.005F);
        put(LEFT_LEG, Y_ROT, -0.005F);
        put(RIGHT_LEG, Z_ROT, 0.005F);
        put(LEFT_LEG, Z_ROT, -0.005F);

        if (riding) {
            add(RIGHT_ARM, X_ROT, (float) (-Math.PI / 5));
            add(LEFT_ARM, X_ROT, (float) (-Math.PI / 5));
            put(RIGHT_LEG, X_ROT, -1.4137167F);
            put(RIGHT_LEG, Y_ROT, (float) (Math.PI / 10));
            put(RIGHT_LEG, Z_ROT, 0.07853982F);
            put(LEFT_LEG, X_ROT, -1.4137167F);
            put(LEFT_LEG, Y_ROT, (float) (-Math.PI / 10));
            put(LEFT_LEG, Z_ROT, -0.07853982F);
        }

        put(RIGHT_ARM, Y_ROT, 0.0F);
        put(LEFT_ARM, Y_ROT, 0.0F);

        HumanoidArm mainArm = entity.getMainArm();
        boolean mainIsRight = mainArm == HumanoidArm.RIGHT;
        int rightPose = armPose(entity, mainIsRight ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        int leftPose = armPose(entity, mainIsRight ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (entity.isUsingItem()) {
            if ((entity.getUsedItemHand() == InteractionHand.MAIN_HAND) == mainIsRight) {
                poseArm(RIGHT_ARM, rightPose, true);
            } else {
                poseArm(LEFT_ARM, leftPose, false);
            }
        } else {
            poseArm(RIGHT_ARM, rightPose, true);
            poseArm(LEFT_ARM, leftPose, false);
        }

        attackAnimation(entity, attackTime, mainArm);

        if (crouching) {
            put(BODY, X_ROT, 0.5F);
            add(RIGHT_ARM, X_ROT, 0.4F);
            add(LEFT_ARM, X_ROT, 0.4F);
            put(RIGHT_LEG, Z, 4.0F);
            put(LEFT_LEG, Z, 4.0F);
            put(RIGHT_LEG, Y, 12.2F);
            put(LEFT_LEG, Y, 12.2F);
            put(HEAD, Y, 4.2F);
            put(BODY, Y, 3.2F);
            put(LEFT_ARM, Y, 5.2F);
            put(RIGHT_ARM, Y, 5.2F);
        } else {
            put(BODY, X_ROT, 0.0F);
            put(RIGHT_LEG, Z, 0.0F);
            put(LEFT_LEG, Z, 0.0F);
            put(RIGHT_LEG, Y, 12.0F);
            put(LEFT_LEG, Y, 12.0F);
            put(HEAD, Y, 0.0F);
            put(BODY, Y, 0.0F);
            put(LEFT_ARM, Y, 2.0F);
            put(RIGHT_ARM, Y, 2.0F);
        }

        if (entity instanceof Zombie || entity instanceof Giant) {
            reachOut(((Mob) entity).isAggressive(), attackTime);
        } else if (entity instanceof AbstractSkeleton archer && archer.isAggressive()
            && archer.getMainHandItem().is(Items.BOW)) {
            poseArm(mainIsRight ? RIGHT_ARM : LEFT_ARM, POSE_BOW, mainIsRight);
        }
        if (entity.isBaby()) {
            for (int axis = 0; axis < 3; axis++) put(HEAD, X_SCALE + axis, BABY_HEAD);
        }

        bob(RIGHT_ARM, ageInTicks, 1.0F);
        bob(LEFT_ARM, ageInTicks, -1.0F);

        if (swimAmount > 0.0F) {
            swim(entity, limbSwing, swimAmount, attackTime, mainArm);
        }

        if (forced != null && EntityPoses.shapes(forced)) {
            EntityPoses.shape(forced, parts, EntityPoses.progress(entity, partialTick), ageInTicks);
        }
    }

    private void reachOut(boolean aggressive, float attackTime) {
        float swing = Mth.sin(attackTime * (float) Math.PI);
        float drop = Mth.sin((1.0F - (1.0F - attackTime) * (1.0F - attackTime)) * (float) Math.PI);
        float raise = -(float) Math.PI / (aggressive ? 1.5F : 2.25F) + swing * 1.2F - drop * 0.4F;
        put(RIGHT_ARM, X_ROT, raise);
        put(LEFT_ARM, X_ROT, raise);
        put(RIGHT_ARM, Y_ROT, swing * 0.6F - 0.1F);
        put(LEFT_ARM, Y_ROT, 0.1F - swing * 0.6F);
        put(RIGHT_ARM, Z_ROT, 0.0F);
        put(LEFT_ARM, Z_ROT, 0.0F);
    }

    private void poseArm(int arm, int pose, boolean right) {
        switch (pose) {
            case POSE_ITEM -> {
                put(arm, X_ROT, get(arm, X_ROT) * 0.5F - (float) (Math.PI / 10));
                put(arm, Y_ROT, 0.0F);
            }
            case POSE_BLOCK -> {
                put(arm, X_ROT, get(arm, X_ROT) * 0.5F - 0.9424779F
                    + Mth.clamp(get(HEAD, X_ROT), (float) (-Math.PI * 4.0 / 9.0), 0.43633232F));
                put(arm, Y_ROT, (right ? -30.0F : 30.0F) * DEG_TO_RAD
                    + Mth.clamp(get(HEAD, Y_ROT), (float) (-Math.PI / 6), (float) (Math.PI / 6)));
            }
            case POSE_BOW -> {
                put(RIGHT_ARM, Y_ROT, -0.1F + get(HEAD, Y_ROT) + (right ? 0.0F : -0.4F));
                put(LEFT_ARM, Y_ROT, 0.1F + get(HEAD, Y_ROT) + (right ? 0.4F : 0.0F));
                put(RIGHT_ARM, X_ROT, (float) (-Math.PI / 2) + get(HEAD, X_ROT));
                put(LEFT_ARM, X_ROT, (float) (-Math.PI / 2) + get(HEAD, X_ROT));
            }
            case POSE_SPEAR -> {
                put(arm, X_ROT, get(arm, X_ROT) * 0.5F - (float) Math.PI);
                put(arm, Y_ROT, 0.0F);
            }
            default -> put(arm, Y_ROT, 0.0F);
        }
    }

    private void attackAnimation(LivingEntity entity, float attackTime, HumanoidArm mainArm) {
        if (attackTime <= 0.0F) return;
        HumanoidArm attacking = entity.swingingArm == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite();
        int arm = attacking == HumanoidArm.RIGHT ? RIGHT_ARM : LEFT_ARM;

        float bodyYRot = Mth.sin(Mth.sqrt(attackTime) * (float) (Math.PI * 2)) * 0.2F;
        if (attacking == HumanoidArm.LEFT) bodyYRot *= -1.0F;
        put(BODY, Y_ROT, bodyYRot);

        put(RIGHT_ARM, Z, Mth.sin(bodyYRot) * 5.0F);
        put(RIGHT_ARM, X, -Mth.cos(bodyYRot) * 5.0F);
        put(LEFT_ARM, Z, -Mth.sin(bodyYRot) * 5.0F);
        put(LEFT_ARM, X, Mth.cos(bodyYRot) * 5.0F);
        add(RIGHT_ARM, Y_ROT, bodyYRot);
        add(LEFT_ARM, Y_ROT, bodyYRot);
        add(LEFT_ARM, X_ROT, bodyYRot);

        float eased = 1.0F - attackTime;
        eased *= eased;
        eased *= eased;
        eased = 1.0F - eased;
        float swing = Mth.sin(eased * (float) Math.PI);
        float lean = Mth.sin(attackTime * (float) Math.PI) * -(get(HEAD, X_ROT) - 0.7F) * 0.75F;
        add(arm, X_ROT, -(swing * 1.2F + lean));
        add(arm, Y_ROT, bodyYRot * 2.0F);
        add(arm, Z_ROT, Mth.sin(attackTime * (float) Math.PI) * -0.4F);
        if (!DualSwingHolder.of(entity)) return;
        int other = arm == RIGHT_ARM ? LEFT_ARM : RIGHT_ARM;
        add(other, X_ROT, -(swing * 1.2F + lean));
        add(other, Y_ROT, bodyYRot * 2.0F);
        add(other, Z_ROT, Mth.sin(attackTime * (float) Math.PI) * -0.4F);
    }

    private void swim(LivingEntity entity, float limbSwing, float swimAmount, float attackTime, HumanoidArm mainArm) {
        float cycle = limbSwing % 26.0F;
        HumanoidArm attacking = entity.swingingArm == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite();
        float right = attacking == HumanoidArm.RIGHT && attackTime > 0.0F ? 0.0F : swimAmount;
        float left = attacking == HumanoidArm.LEFT && attackTime > 0.0F ? 0.0F : swimAmount;
        if (!entity.isUsingItem()) {
            if (cycle < 14.0F) {
                put(LEFT_ARM, X_ROT, rotlerpRad(left, get(LEFT_ARM, X_ROT), 0.0F));
                put(RIGHT_ARM, X_ROT, Mth.lerp(right, get(RIGHT_ARM, X_ROT), 0.0F));
                put(LEFT_ARM, Y_ROT, rotlerpRad(left, get(LEFT_ARM, Y_ROT), (float) Math.PI));
                put(RIGHT_ARM, Y_ROT, Mth.lerp(right, get(RIGHT_ARM, Y_ROT), (float) Math.PI));
                put(LEFT_ARM, Z_ROT, rotlerpRad(left, get(LEFT_ARM, Z_ROT),
                    (float) Math.PI + 1.8707964F * quadraticArmUpdate(cycle) / quadraticArmUpdate(14.0F)));
                put(RIGHT_ARM, Z_ROT, Mth.lerp(right, get(RIGHT_ARM, Z_ROT),
                    (float) Math.PI - 1.8707964F * quadraticArmUpdate(cycle) / quadraticArmUpdate(14.0F)));
            } else if (cycle < 22.0F) {
                float t = (cycle - 14.0F) / 8.0F;
                put(LEFT_ARM, X_ROT, rotlerpRad(left, get(LEFT_ARM, X_ROT), (float) (Math.PI / 2) * t));
                put(RIGHT_ARM, X_ROT, Mth.lerp(right, get(RIGHT_ARM, X_ROT), (float) (Math.PI / 2) * t));
                put(LEFT_ARM, Y_ROT, rotlerpRad(left, get(LEFT_ARM, Y_ROT), (float) Math.PI));
                put(RIGHT_ARM, Y_ROT, Mth.lerp(right, get(RIGHT_ARM, Y_ROT), (float) Math.PI));
                put(LEFT_ARM, Z_ROT, rotlerpRad(left, get(LEFT_ARM, Z_ROT), 5.012389F - 1.8707964F * t));
                put(RIGHT_ARM, Z_ROT, Mth.lerp(right, get(RIGHT_ARM, Z_ROT), 1.2707963F + 1.8707964F * t));
            } else if (cycle < 26.0F) {
                float t = (cycle - 22.0F) / 4.0F;
                put(LEFT_ARM, X_ROT, rotlerpRad(left, get(LEFT_ARM, X_ROT), (float) (Math.PI / 2) - (float) (Math.PI / 2) * t));
                put(RIGHT_ARM, X_ROT, Mth.lerp(right, get(RIGHT_ARM, X_ROT), (float) (Math.PI / 2) - (float) (Math.PI / 2) * t));
                put(LEFT_ARM, Y_ROT, rotlerpRad(left, get(LEFT_ARM, Y_ROT), (float) Math.PI));
                put(RIGHT_ARM, Y_ROT, Mth.lerp(right, get(RIGHT_ARM, Y_ROT), (float) Math.PI));
                put(LEFT_ARM, Z_ROT, rotlerpRad(left, get(LEFT_ARM, Z_ROT), (float) Math.PI));
                put(RIGHT_ARM, Z_ROT, Mth.lerp(right, get(RIGHT_ARM, Z_ROT), (float) Math.PI));
            }
        }
        put(LEFT_LEG, X_ROT, Mth.lerp(swimAmount, get(LEFT_LEG, X_ROT),
            0.3F * Mth.cos(limbSwing * 0.33333334F + (float) Math.PI)));
        put(RIGHT_LEG, X_ROT, Mth.lerp(swimAmount, get(RIGHT_LEG, X_ROT), 0.3F * Mth.cos(limbSwing * 0.33333334F)));
    }

    private void bob(int arm, float ageInTicks, float sign) {
        add(arm, Z_ROT, sign * (Mth.cos(ageInTicks * 0.09F) * 0.05F + 0.05F));
        add(arm, X_ROT, sign * Mth.sin(ageInTicks * 0.067F) * 0.05F);
    }

    private void applyPowers(LivingEntity entity, ModelPartTimeline timeline, double now, boolean firstPerson) {
        List<ModelPartTimeline.Slot> slots = timeline.update(entity, now);
        for (int i = 0; i < slots.size(); i++) {
            ModelPartTimeline.Slot slot = slots.get(i);
            float weight = slot.weight();
            if (weight <= 0.0F) continue;
            if (!slot.rendersIn(firstPerson)) continue;
            ModelPartTransformation transformation = slot.transformation();
            BodyPart bodyPart = transformation.bodyPart();
            if (transformation.type() == ModelPartTransformation.Type.REACH) {
                reachLimbs(transformation.bodyPart(entity), slot, weight, firstPerson);
                continue;
            }
            if (bodyPart.isGroup()) {
                if (PoseMath.isSpatial(transformation.type())) {
                    applyGroup(bodyPart, transformation, slot.value(), weight);
                }
                continue;
            }
            int part = indexOf(bodyPart);
            if (part < 0) continue;
            apply(parts, part * STRIDE, transformation, slot.value(), weight);
        }
    }

    private void applyGroup(BodyPart bodyPart, ModelPartTransformation transformation, float value, float weight) {
        if (pivot == null) {
            pivot = new float[3];
            scratch = new double[3];
        }
        groupPivot(bodyPart, transformation, parts, scratch, pivot);
        int limbs = bodyPart.limbs();
        boolean override = transformation.overrideAnimation();
        for (int limb = 0; limb < PART_COUNT; limb++) {
            if ((limbs & (1 << limb)) == 0) continue;
            PoseMath.applyGroup(transformation.type(), parts, limb * STRIDE, value, weight, override,
                pivot[0], pivot[1], pivot[2]);
        }
    }

    private void reachLimbs(BodyPart bodyPart, ModelPartTimeline.Slot slot, float weight, boolean firstPerson) {
        if (!slot.hasTarget() || bodyPart.models() == 0) return;
        float blend = Mth.clamp(slot.value(), 0.0F, 1.0F) * weight;
        int limbs = bodyPart.limbs();
        for (int limb = 0; limb < PART_COUNT; limb++) {
            if ((limbs & (1 << limb)) == 0) continue;
            int box = limb * 6;
            float endX = (BOXES[box] + BOXES[box + 3]) * 0.5F;
            float endY = BOXES[box + 4];
            float endZ = (BOXES[box + 2] + BOXES[box + 5]) * 0.5F;
            if (firstPerson && (limb == RIGHT_ARM || limb == LEFT_ARM)) {
                if (body == null) {
                    body = new float[STRIDE];
                    matrix = new double[FirstPersonFrame.MATRIX_SIZE];
                }
                FirstPersonFrame.reach(limb == RIGHT_ARM, parts, limb * STRIDE, endX, endY, endZ,
                    slot.targetX(), slot.targetY(), slot.targetZ(), blend, body, matrix);
                continue;
            }
            PoseMath.reach(parts, limb * STRIDE, endX, endY, endZ,
                slot.targetX(), slot.targetY(), slot.targetZ(), blend);
        }
    }

    public static void groupPivot(BodyPart bodyPart, ModelPartTransformation transformation, float[] limbPoses,
                                  double[] scratch, float[] out) {
        if (setPivot(transformation, out) || bodyPart.pointInto(limbPoses, scratch, out)) return;
        Arrays.fill(out, 0, 3, 0.0F);
    }

    static void groupPivot(BodyPart bodyPart, ModelPartTransformation transformation, LimbSpace limbs,
                           double[] scratch, float[] out) {
        if (setPivot(transformation, out) || bodyPart.pointInto(limbs, scratch, out)) return;
        Arrays.fill(out, 0, 3, 0.0F);
    }

    private static boolean setPivot(ModelPartTransformation transformation, float[] out) {
        if (transformation.pivot().isEmpty()) return false;
        Vector pivot = transformation.pivot().get();
        out[0] = pivot.x();
        out[1] = pivot.y();
        out[2] = pivot.z();
        return true;
    }

    static void apply(float[] poses, int at, ModelPartTransformation transformation, float value, float weight) {
        boolean override = transformation.overrideAnimation();
        switch (transformation.type()) {
            case PITCH -> turn(poses, at + X_ROT, override, value, weight);
            case YAW -> turn(poses, at + Y_ROT, override, value, weight);
            case ROLL -> turn(poses, at + Z_ROT, override, value, weight);
            case X_SCALE -> poses[at + X_SCALE] = 1.0F + value * weight;
            case Y_SCALE -> poses[at + Y_SCALE] = 1.0F + value * weight;
            case Z_SCALE -> poses[at + Z_SCALE] = 1.0F + value * weight;
            case PIVOT_X -> poses[at + X] += value * weight;
            case PIVOT_Y -> poses[at + Y] += value * weight;
            case PIVOT_Z -> poses[at + Z] += value * weight;
            default -> {}
        }
    }

    private static void turn(float[] poses, int at, boolean override, float value, float weight) {
        poses[at] += (override ? value - poses[at] : value) * weight;
    }

    public static int indexOf(BodyPart part) {
        if (part.isGroup() || (part.models() & BodyPart.LIMB_MODELS) == 0) return -1;
        return singleLimb(part);
    }

    public static int singleLimb(BodyPart part) {
        int limbs = part.limbs();
        return Integer.bitCount(limbs) == 1 ? Integer.numberOfTrailingZeros(limbs) : -1;
    }

    private static int armPose(LivingEntity entity, InteractionHand hand) {
        ItemStack stack = entity.getItemInHand(hand);
        if (stack.isEmpty()) return POSE_EMPTY;
        if (entity.isUsingItem() && entity.getUsedItemHand() == hand && entity.getUseItemRemainingTicks() > 0) {
            UseAnim anim = stack.getUseAnimation();
            if (anim == UseAnim.BLOCK) return POSE_BLOCK;
            if (anim == UseAnim.BOW) return POSE_BOW;
            if (anim == UseAnim.SPEAR) return POSE_SPEAR;
        }
        return POSE_ITEM;
    }

    private static float rotlerpRad(float delta, float from, float to) {
        float diff = (to - from) % (float) (Math.PI * 2);
        if (diff < (float) -Math.PI) diff += (float) (Math.PI * 2);
        if (diff >= (float) Math.PI) diff -= (float) (Math.PI * 2);
        return from + delta * diff;
    }

    private static float quadraticArmUpdate(float value) {
        return -65.0F * value + value * value;
    }
}
