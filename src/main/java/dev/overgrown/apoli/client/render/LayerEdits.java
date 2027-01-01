package dev.overgrown.apoli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.data.BodyAttachments;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.BodyParts;
import dev.overgrown.apoli.data.HumanoidPose;
import dev.overgrown.apoli.data.ModelPartTimeline;
import dev.overgrown.apoli.data.ModelPartTransformation;
import dev.overgrown.apoli.data.PoseMath;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.EntityModel;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class LayerEdits {
    private LayerEdits() {}

    public static final int NONE = 0;
    public static final int EDITED = 1;
    public static final int HIDDEN = 2;

    private static final float[] POSE = new float[PoseMath.STRIDE];
    private static final float[] LIMBS = new float[ModelLimbs.POSES];
    private static final float[] POINT = new float[3];
    private static final double[] SCRATCH = new double[3];
    private static final Quaternionf ROTATION = new Quaternionf();

    public static int resolve(LivingEntity entity, int layer, boolean firstPerson) {
        if ((ModelPartAnimator.attachments(entity) & layer) == 0) return NONE;
        List<ModelPartTimeline.Slot> slots = ModelPartAnimator.update(entity);
        boolean edited = false;
        boolean hidden = false;
        float[] pose = POSE;
        for (int i = 0; i < slots.size(); i++) {
            ModelPartTimeline.Slot slot = slots.get(i);
            float weight = slot.weight();
            if (weight <= 0.0F || !slot.rendersIn(firstPerson)) continue;
            ModelPartTransformation transformation = slot.transformation();
            if ((transformation.bodyPart().sided(entity).attachments() & layer) == 0) continue;
            if (!edited) {
                PoseMath.reset(pose, 0);
                edited = true;
            }
            float value = slot.value();
            boolean override = transformation.overrideAnimation();
            switch (transformation.type()) {
                case PITCH -> pose[PoseMath.X_ROT] = rotate(pose[PoseMath.X_ROT], value, weight, override);
                case YAW -> pose[PoseMath.Y_ROT] = rotate(pose[PoseMath.Y_ROT], value, weight, override);
                case ROLL -> pose[PoseMath.Z_ROT] = rotate(pose[PoseMath.Z_ROT], value, weight, override);
                case X_SCALE -> pose[PoseMath.X_SCALE] = 1.0F + value * weight;
                case Y_SCALE -> pose[PoseMath.Y_SCALE] = 1.0F + value * weight;
                case Z_SCALE -> pose[PoseMath.Z_SCALE] = 1.0F + value * weight;
                case PIVOT_X -> pose[PoseMath.X] += value * weight;
                case PIVOT_Y -> pose[PoseMath.Y] += value * weight;
                case PIVOT_Z -> pose[PoseMath.Z] += value * weight;
                case VISIBLE -> {
                    if (weight >= 0.5F) hidden = value == 0.0F;
                }
                case HIDDEN -> {
                    if (weight >= 0.5F) hidden = value != 0.0F;
                }
                default -> {
                }
            }
        }
        if (hidden) return HIDDEN;
        return edited ? EDITED : NONE;
    }

    public static void apply(PoseStack poseStack) {
        float[] pose = POSE;
        if (pose[PoseMath.X] != 0.0F || pose[PoseMath.Y] != 0.0F || pose[PoseMath.Z] != 0.0F) {
            poseStack.translate(pose[PoseMath.X] / 16.0F, pose[PoseMath.Y] / 16.0F, pose[PoseMath.Z] / 16.0F);
        }
        if (pose[PoseMath.X_ROT] != 0.0F || pose[PoseMath.Y_ROT] != 0.0F || pose[PoseMath.Z_ROT] != 0.0F) {
            poseStack.mulPose(ROTATION.rotationZYX(pose[PoseMath.Z_ROT], pose[PoseMath.Y_ROT], pose[PoseMath.X_ROT]));
        }
        if (pose[PoseMath.X_SCALE] != 1.0F || pose[PoseMath.Y_SCALE] != 1.0F || pose[PoseMath.Z_SCALE] != 1.0F) {
            poseStack.scale(pose[PoseMath.X_SCALE], pose[PoseMath.Y_SCALE], pose[PoseMath.Z_SCALE]);
        }
    }

    public static void applyWorn(PoseStack poseStack, EntityModel<?> wearer, int layer) {
        BodyPart part = partOf(layer);
        ModelPartIndex index = ModelLimbs.posesInto(wearer, LIMBS);
        ModelLimbs.pointInto(index, LIMBS, part, SCRATCH, POINT);
        int limb = HumanoidPose.singleLimb(part);
        int at = limb * PoseMath.STRIDE;
        poseStack.translate(POINT[0] / 16.0F, POINT[1] / 16.0F, POINT[2] / 16.0F);
        if (limb >= 0) turnTo(poseStack, at, false);
        apply(poseStack);
        if (limb >= 0) turnTo(poseStack, at, true);
        poseStack.translate(-POINT[0] / 16.0F, -POINT[1] / 16.0F, -POINT[2] / 16.0F);
    }

    private static void turnTo(PoseStack poseStack, int at, boolean back) {
        ROTATION.rotationZYX(LIMBS[at + PoseMath.Z_ROT], LIMBS[at + PoseMath.Y_ROT], LIMBS[at + PoseMath.X_ROT]);
        poseStack.mulPose(back ? ROTATION.conjugate() : ROTATION);
    }

    private static BodyPart partOf(int layer) {
        return switch (layer) {
            case BodyAttachments.ARMOR_HEAD -> BodyParts.ARMOR_HEAD;
            case BodyAttachments.ARMOR_CHEST -> BodyParts.ARMOR_CHEST;
            case BodyAttachments.ARMOR_LEGS -> BodyParts.ARMOR_LEGS;
            case BodyAttachments.ARMOR_FEET -> BodyParts.ARMOR_FEET;
            case BodyAttachments.CLOAK -> BodyParts.CAPE;
            case BodyAttachments.ELYTRA -> BodyParts.ELYTRA;
            case BodyAttachments.HEAD_ITEM -> BodyParts.HEAD_ITEM;
            case BodyAttachments.LEFT_ITEM -> BodyParts.LEFT_ITEM;
            default -> BodyParts.RIGHT_ITEM;
        };
    }

    private static float rotate(float current, float value, float weight, boolean override) {
        return override ? current + (value - current) * weight : current + value * weight;
    }
}
