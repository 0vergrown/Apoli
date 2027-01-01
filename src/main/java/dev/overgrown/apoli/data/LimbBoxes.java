package dev.overgrown.apoli.data;

import java.util.Arrays;

public class LimbBoxes implements LimbSpace {
    protected static final int COUNT = HumanoidPose.PART_COUNT;
    protected static final int BOX = 6;
    private static final float LONG = 1.3F;
    private static final float SHOULDER = 2.0F;
    private static final float CROWN = 0.12F;
    private static final float FACE = 0.25F;
    private static final float LEVEL = 0.1F;

    protected final int[] parts;
    protected final int[] single;
    protected final float[] boxes;
    protected float[] poses;
    protected boolean lying;
    protected boolean prone;
    protected boolean upright;
    private final float[] point = new float[3];

    protected LimbBoxes(int slots) {
        this.parts = new int[COUNT];
        this.single = new int[COUNT];
        this.boxes = new float[slots * BOX];
        Arrays.fill(single, -1);
    }

    protected LimbBoxes(LimbBoxes shape, float[] poses) {
        this.parts = shape.parts;
        this.single = shape.single;
        this.boxes = shape.boxes;
        this.lying = shape.lying;
        this.prone = shape.prone;
        this.upright = shape.upright;
        this.poses = poses;
    }

    public final float min(int slot, int axis) {
        return boxes[slot * BOX + axis];
    }

    public final float max(int slot, int axis) {
        return boxes[slot * BOX + 3 + axis];
    }

    @Override
    public void limbPoint(int limb, float x, float y, float z, double[] out) {
        boolean own = parts[limb] > 0;
        if (own && x == 0.0F && y == 0.0F && z == 0.0F && limb != HumanoidPose.BODY) {
            int box = pivotSlot(limb) * BOX;
            boolean head = limb == HumanoidPose.HEAD;
            PoseMath.localToParent(poses, pivotSlot(limb) * PoseMath.STRIDE, head ? within(box, 0) : 0.0F,
                head ? within(box, 1) : 0.0F, head ? within(box, 2) : 0.0F, out);
            return;
        }
        if (own && single[limb] >= 0 && limb >= HumanoidPose.RIGHT_ARM) {
            double sumX = 0.0;
            double sumY = 0.0;
            double sumZ = 0.0;
            for (int i = 0; i < parts[limb]; i++) {
                boxPoint(single[limb] + i, limb, x, y, z, out);
                sumX += out[0];
                sumY += out[1];
                sumZ += out[2];
            }
            out[0] = sumX / parts[limb];
            out[1] = sumY / parts[limb];
            out[2] = sumZ / parts[limb];
            return;
        }
        if (own) {
            boxPoint(limb, limb, x, y, z, out);
            return;
        }
        boolean arm = limb == HumanoidPose.RIGHT_ARM || limb == HumanoidPose.LEFT_ARM;
        HumanoidPose.restPoint(limb, x, y, z, point);
        if (prone && arm) {
            point[1] = SHOULDER;
            point[2] = HumanoidPose.boxMin(HumanoidPose.BODY, 2);
        }
        boxPoint(HumanoidPose.BODY, HumanoidPose.BODY, point[0], point[1], point[2], out);
    }

    public final int limbAt(int slot, int limb, double y, double z) {
        if (limb != HumanoidPose.BODY || parts[HumanoidPose.HEAD] > 0) return limb;
        int box = slot * BOX;
        boolean head = facesAhead(box) ? part(box, 2, z) <= FACE : part(box, 1, y) <= CROWN;
        return head ? HumanoidPose.HEAD : limb;
    }

    public final void humanPoint(int slot, int limb, double x, double y, double z, double[] out) {
        int box = slot * BOX;
        float across = part(box, 0, x);
        float down = part(box, 1, y);
        float back = part(box, 2, z);
        int along = limb < HumanoidPose.RIGHT_ARM ? 1 : longest(box);
        if (along != 1) {
            float share = along == 0 ? across : back;
            down = reachesAhead(box, along) ? share : 1.0F - share;
            across = 0.5F;
            back = 0.5F;
        } else if (lying && limb == HumanoidPose.BODY) {
            float spine = back;
            back = 1.0F - down;
            down = spine;
        } else if (limb == HumanoidPose.HEAD && parts[limb] == 0) {
            if (facesAhead(box)) back /= FACE;
            else down /= CROWN;
        }
        out[0] = blend(HumanoidPose.boxMin(limb, 0), HumanoidPose.boxMax(limb, 0), across);
        out[1] = blend(HumanoidPose.boxMin(limb, 1), HumanoidPose.boxMax(limb, 1), down);
        out[2] = blend(HumanoidPose.boxMin(limb, 2), HumanoidPose.boxMax(limb, 2), back);
    }

    protected final int pivotSlot(int limb) {
        return parts[limb] == 1 && single[limb] >= 0 ? single[limb] : limb;
    }

    private float within(int box, int axis) {
        return Math.max(boxes[box + axis], Math.min(boxes[box + 3 + axis], 0.0F));
    }

    private void boxPoint(int slot, int limb, float x, float y, float z, double[] out) {
        float across = x == 0.0F ? 0.5F : share(limb, 0, x);
        float down = share(limb, 1, y);
        float back = share(limb, 2, z);
        boolean flat = lying && limb == HumanoidPose.BODY;
        int box = slot * BOX;
        int along = limb < HumanoidPose.RIGHT_ARM ? 1 : longest(box);
        if (along != 1) {
            for (int axis = 0; axis < 3; axis++) point[axis] = blend(boxes[box + axis], boxes[box + 3 + axis], 0.5F);
            point[along] = blend(boxes[box + along], boxes[box + 3 + along], reachesAhead(box, along) ? down : 1.0F - down);
            PoseMath.localToParent(poses, slot * PoseMath.STRIDE, point[0], point[1], point[2], out);
            return;
        }
        PoseMath.localToParent(poses, slot * PoseMath.STRIDE,
            blend(boxes[box], boxes[box + 3], across),
            blend(boxes[box + 1], boxes[box + 4], flat ? 1.0F - back : down),
            blend(boxes[box + 2], boxes[box + 5], flat ? down : back), out);
    }

    protected static boolean leads(float x, float z, float otherX, float otherZ, boolean right) {
        if (Math.abs(z - otherZ) > LEVEL) return z < otherZ;
        return right ? x < otherX : x > otherX;
    }

    private boolean facesAhead(int box) {
        return boxes[box + 5] - boxes[box + 2] > (boxes[box + 4] - boxes[box + 1]) * LONG;
    }

    private boolean reachesAhead(int box, int axis) {
        return Math.abs(boxes[box + 3 + axis]) > Math.abs(boxes[box + axis]);
    }

    private int longest(int box) {
        if (upright) return 1;
        float high = (boxes[box + 4] - boxes[box + 1]) * LONG;
        float wide = boxes[box + 3] - boxes[box];
        float deep = boxes[box + 5] - boxes[box + 2];
        if (wide <= high && deep <= high) return 1;
        return wide >= deep ? 0 : 2;
    }

    private float part(int box, int axis, double value) {
        float min = boxes[box + axis];
        float max = boxes[box + 3 + axis];
        return max - min < 1.0E-4F ? 0.5F : (float) Math.max(0.0, Math.min(1.0, (value - min) / (max - min)));
    }

    private static float share(int limb, int axis, float value) {
        float min = HumanoidPose.boxMin(limb, axis);
        float max = HumanoidPose.boxMax(limb, axis);
        return Math.max(0.0F, Math.min(1.0F, (value - min) / (max - min)));
    }

    private static float blend(float min, float max, float share) {
        return min + (max - min) * share;
    }
}
