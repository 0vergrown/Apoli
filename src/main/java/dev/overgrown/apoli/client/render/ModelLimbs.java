package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.BodyParts;
import dev.overgrown.apoli.data.HumanoidPose;
import dev.overgrown.apoli.data.LimbBoxes;
import dev.overgrown.apoli.data.PoseMath;
import dev.overgrown.apoli.mixin.modelparts.AgeableListModelBabyAccessor;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class ModelLimbs extends LimbBoxes {
    private static final int EXTRA = 24;
    private static final float LYING = 1.18F;
    public static final int POSES = (COUNT + EXTRA) * PoseMath.STRIDE;

    private static final float[] POSE = new float[PoseMath.STRIDE];
    private static final float[] REST = new float[PoseMath.STRIDE];
    private static final float[] TURN = new float[PoseMath.STRIDE];
    private static final float[] ABOVE = new float[PoseMath.STRIDE];
    private static final double[] MATRICES = new double[PoseMath.MATRICES];

    private final ModelPartIndex index;
    private final int[][] tops = new int[COUNT][];
    private final boolean human;

    ModelLimbs(ModelPartIndex index) {
        super(COUNT + EXTRA);
        this.index = index;
        for (int limb = 0; limb < COUNT; limb++) {
            int[] found = index.topsOfLimb(limb);
            tops[limb] = measure(found, limb, limb) ? found : null;
        }
        if (tops[HumanoidPose.BODY] == null) {
            int[] all = tops[HumanoidPose.HEAD] != null ? tops[HumanoidPose.HEAD] : index.tops(BodyParts.WHOLE);
            tops[HumanoidPose.BODY] = all;
            if (!measure(all, tops[HumanoidPose.HEAD] != null ? HumanoidPose.HEAD : -1, HumanoidPose.BODY)) {
                for (int axis = 0; axis < 3; axis++) {
                    boxes[HumanoidPose.BODY * BOX + axis] = HumanoidPose.boxMin(HumanoidPose.BODY, axis);
                    boxes[HumanoidPose.BODY * BOX + axis + 3] = HumanoidPose.boxMax(HumanoidPose.BODY, axis);
                }
            }
        }
        settleBody();
        uncrossArms();
        reachWithFrontLeg(HumanoidPose.RIGHT_ARM, HumanoidPose.RIGHT_LEG);
        reachWithFrontLeg(HumanoidPose.LEFT_ARM, HumanoidPose.LEFT_LEG);
        human = sameLength(HumanoidPose.RIGHT_ARM) && sameLength(HumanoidPose.LEFT_ARM)
            && sameLength(HumanoidPose.RIGHT_LEG) && sameLength(HumanoidPose.LEFT_LEG);
        splitLimbs();
        for (int limb = 0; limb < COUNT; limb++) parts[limb] = tops[limb] == null ? 0 : tops[limb].length;
    }

    private void settleBody() {
        int body = HumanoidPose.BODY * BOX;
        lying = boxes[body + 5] - boxes[body + 2] > (boxes[body + 4] - boxes[body + 1]) * LYING;
        prone = lying;
    }

    private void uncrossArms() {
        int[] right = tops[HumanoidPose.RIGHT_ARM];
        if (right == null || !Arrays.equals(right, tops[HumanoidPose.LEFT_ARM])) return;
        int box = HumanoidPose.RIGHT_ARM * BOX;
        float middle = (boxes[box] + boxes[box + 3]) * 0.5F;
        boxes[box + 3] = middle;
        boxes[HumanoidPose.LEFT_ARM * BOX] = middle;
    }

    private void reachWithFrontLeg(int arm, int leg) {
        int[] legs = tops[leg];
        if (tops[arm] != null || legs == null || legs.length < 2) return;
        int front = legs[0];
        float x = 0.0F;
        float z = Float.POSITIVE_INFINITY;
        for (int top : legs) {
            index.modelPose(top, POSE, ABOVE, true);
            if (!leads(POSE[PoseMath.X], POSE[PoseMath.Z], x, z, arm == HumanoidPose.RIGHT_ARM)) continue;
            x = POSE[PoseMath.X];
            z = POSE[PoseMath.Z];
            front = top;
        }
        int[] found = {front};
        if (measure(found, leg, arm)) tops[arm] = found;
    }

    private boolean sameLength(int limb) {
        return tops[limb] == null || Math.abs(boxes[limb * BOX + 4] - HumanoidPose.boxMax(limb, 1)) <= 1.5F;
    }

    private void splitLimbs() {
        int next = COUNT;
        for (int limb = HumanoidPose.RIGHT_ARM; limb < COUNT; limb++) {
            int[] found = tops[limb];
            if (found == null || found.length < 2 || next + found.length > COUNT + EXTRA) continue;
            int first = next;
            boolean all = true;
            for (int top : found) all &= measure(new int[]{top}, limb, next++);
            if (all) single[limb] = first;
        }
    }

    @Nullable
    public static ModelPartIndex posesInto(EntityModel<?> model, float[] out) {
        ModelPartIndex index = null;
        if (model instanceof HumanoidModel<?> humanoid) {
            ModelPartLookup.limbPosesInto(humanoid, out);
            if (!(model instanceof PlayerModel<?>)) {
                ModelPartIndex own = ModelPartIndex.of(model);
                if (!own.limbs().human) index = own;
            }
        } else {
            index = ModelPartIndex.of(model);
            index.limbs().posesInto(out);
        }
        if (model.young && model instanceof AgeableListModel<?> ageable) shrink((AgeableListModelBabyAccessor) ageable, out);
        return index;
    }

    public static boolean pointInto(@Nullable ModelPartIndex index, float[] poses, BodyPart part, double[] scratch,
                                    float[] out) {
        if (index == null) return part.pointInto(poses, scratch, out);
        ModelLimbs limbs = index.limbs();
        limbs.poses = poses;
        return part.pointInto(limbs, scratch, out);
    }

    static float babyHeadScale(AgeableListModelBabyAccessor baby) {
        return baby.apoli$scaleHead() ? 1.5F / baby.apoli$babyHeadScale() : 1.0F;
    }

    static float babyBodyScale(AgeableListModelBabyAccessor baby) {
        return 1.0F / baby.apoli$babyBodyScale();
    }

    private static void shrink(AgeableListModelBabyAccessor baby, float[] poses) {
        for (int at = 0; at < poses.length; at += PoseMath.STRIDE) {
            boolean head = at == HumanoidPose.HEAD * PoseMath.STRIDE;
            float scale = head ? babyHeadScale(baby) : babyBodyScale(baby);
            poses[at + PoseMath.X] *= scale;
            poses[at + PoseMath.Y] = (poses[at + PoseMath.Y] + (head ? baby.apoli$babyYHeadOffset() : baby.apoli$bodyYOffset())) * scale;
            poses[at + PoseMath.Z] = (poses[at + PoseMath.Z] + (head ? baby.apoli$babyZHeadOffset() : 0.0F)) * scale;
            poses[at + PoseMath.X_SCALE] *= scale;
            poses[at + PoseMath.Y_SCALE] *= scale;
            poses[at + PoseMath.Z_SCALE] *= scale;
        }
    }

    private boolean measure(int[] found, int limb, int into) {
        int at = into * BOX;
        for (int axis = 0; axis < 3; axis++) {
            boxes[at + axis] = Float.POSITIVE_INFINITY;
            boxes[at + 3 + axis] = Float.NEGATIVE_INFINITY;
        }
        float x = 0.0F;
        float y = 0.0F;
        float z = 0.0F;
        for (int top : found) {
            index.modelPose(top, POSE, ABOVE, true);
            x += POSE[PoseMath.X] / found.length;
            y += POSE[PoseMath.Y] / found.length;
            z += POSE[PoseMath.Z] / found.length;
            if (limb == HumanoidPose.BODY) measureCubes(top, at);
            else measureAll(top, limb, at);
        }
        if (limb == HumanoidPose.BODY && boxes[at] > boxes[at + 3]) {
            for (int top : found) measureAll(top, limb, at);
        }
        if (boxes[at] > boxes[at + 3]) return false;
        boxes[at] -= x;
        boxes[at + 1] -= y;
        boxes[at + 2] -= z;
        boxes[at + 3] -= x;
        boxes[at + 4] -= y;
        boxes[at + 5] -= z;
        return true;
    }

    private void measureAll(int top, int limb, int at) {
        boolean plain = false;
        for (int i = top; i < index.end(top); i++) {
            if (limb >= 0 && (!index.onLimb(i, limb) || index.adorns(i))) continue;
            plain |= measureCubes(i, at);
        }
        if (plain || limb < 0) return;
        for (int i = top; i < index.end(top); i++) {
            if (index.onLimb(i, limb)) measureCubes(i, at);
        }
    }

    private boolean measureCubes(int part, int at) {
        List<ModelPart.Cube> cubes = ModelPartIndex.cubesOf(index.part(part));
        if (cubes.isEmpty()) return false;
        index.modelPose(part, POSE, ABOVE, true);
        for (int c = 0; c < cubes.size(); c++) {
            ModelPart.Cube cube = cubes.get(c);
            for (int corner = 0; corner < 8; corner++) {
                PoseMath.localToParent(POSE, 0, (corner & 1) == 0 ? cube.minX : cube.maxX,
                    (corner & 2) == 0 ? cube.minY : cube.maxY, (corner & 4) == 0 ? cube.minZ : cube.maxZ, MATRICES);
                for (int axis = 0; axis < 3; axis++) {
                    boxes[at + axis] = Math.min(boxes[at + axis], (float) MATRICES[axis]);
                    boxes[at + 3 + axis] = Math.max(boxes[at + 3 + axis], (float) MATRICES[axis]);
                }
            }
        }
        return true;
    }

    void posesInto(float[] out) {
        poseInto(HumanoidPose.BODY, out);
        for (int limb = 0; limb < COUNT; limb++) {
            if (limb == HumanoidPose.BODY) continue;
            if (tops[limb] != null) poseInto(limb, out);
            else System.arraycopy(out, HumanoidPose.BODY * PoseMath.STRIDE, out, limb * PoseMath.STRIDE, PoseMath.STRIDE);
        }
    }

    private void poseInto(int limb, float[] out) {
        int at = limb * PoseMath.STRIDE;
        int[] found = tops[limb];
        boolean alike = found.length > 0;
        PoseMath.reset(out, at);
        for (int i = 0; i < found.length; i++) {
            index.modelPose(found[i], POSE, ABOVE, false);
            index.modelPose(found[i], REST, ABOVE, true);
            System.arraycopy(POSE, 0, TURN, 0, PoseMath.STRIDE);
            PoseMath.turnSince(REST, 0, POSE, 0, TURN, 0, MATRICES);
            if (single[limb] >= 0) System.arraycopy(TURN, 0, out, (single[limb] + i) * PoseMath.STRIDE, PoseMath.STRIDE);
            out[at + PoseMath.X] += TURN[PoseMath.X] / found.length;
            out[at + PoseMath.Y] += TURN[PoseMath.Y] / found.length;
            out[at + PoseMath.Z] += TURN[PoseMath.Z] / found.length;
            for (int field = PoseMath.X_ROT; field < PoseMath.STRIDE; field++) {
                if (i == 0) out[at + field] = TURN[field];
                else alike &= Math.abs(out[at + field] - TURN[field]) < 1.0E-4F;
            }
        }
        if (alike) return;
        for (int field = PoseMath.X_ROT; field < PoseMath.STRIDE; field++) {
            out[at + field] = field < PoseMath.X_SCALE ? 0.0F : 1.0F;
        }
    }
}
