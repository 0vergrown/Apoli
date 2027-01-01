package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.access.BodyEditFollow;
import dev.overgrown.apoli.compat.entitymodelfeatures.EntityModelFeaturesCompat;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.HumanoidPose;
import dev.overgrown.apoli.data.ModelPartTimeline;
import dev.overgrown.apoli.data.ModelPartTransformation;
import dev.overgrown.apoli.data.PoseMath;
import dev.overgrown.apoli.mixin.modelparts.AgeableListModelBabyAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PiglinModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class EditedModels {
    private static final int MAX_DEPTH = 8;
    private static final int MAX_COPIES = 8;
    private static final Frame[] FRAMES = new Frame[MAX_DEPTH];
    private static final float[] LIMBS = new float[ModelLimbs.POSES];
    private static final float[] POSE = new float[PoseMath.STRIDE];
    private static final float[] ABOVE = new float[PoseMath.STRIDE];
    private static final float[] END = new float[3];
    private static final float[] POINT = new float[3];
    private static final double[] MATRICES = new double[PoseMath.MATRICES];
    private static int depth;
    private static boolean editing;

    static {
        for (int i = 0; i < MAX_DEPTH; i++) FRAMES[i] = new Frame();
    }

    private EditedModels() {}

    private static final class Frame {
        private final PartSaves main = new PartSaves();
        private final PartSaves follower = new PartSaves();
        private final EntityModel<?>[] copies = new EntityModel<?>[MAX_COPIES];
        private int copyCount;
        private float[] pivots = new float[12];
        @Nullable
        private LivingEntity entity;
        @Nullable
        private EntityModel<?> model;
        @Nullable
        private EntityModel<?> following;
        private List<ModelPartTimeline.Slot> slots = List.of();

        private boolean holdsCopy(EntityModel<?> model) {
            for (int i = 0; i < copyCount; i++) {
                if (copies[i] == model) return true;
            }
            return false;
        }

        private void close() {
            entity = null;
            if (model == null) return;
            follower.restore();
            main.restore();
            model = null;
            following = null;
            slots = List.of();
            Arrays.fill(copies, 0, copyCount, null);
            copyCount = 0;
        }
    }

    public static void begin(LivingEntity entity) {
        if (depth < MAX_DEPTH) FRAMES[depth].entity = entity;
        depth++;
        editing = false;
    }

    public static void end() {
        if (depth == 0) return;
        depth--;
        if (depth < MAX_DEPTH) FRAMES[depth].close();
        editing = depth > 0 && depth <= MAX_DEPTH && FRAMES[depth - 1].model != null;
    }

    public static void reset() {
        while (depth > 0) end();
    }

    private static boolean editable(EntityModel<?> model) {
        return !(model instanceof PlayerModel<?>) || model instanceof PiglinModel<?>;
    }

    public static boolean handles(LivingEntity entity, EntityModel<?> model) {
        return depth > 0 && depth <= MAX_DEPTH && FRAMES[depth - 1].entity == entity && editable(model);
    }

    public static void edit(LivingEntity entity, EntityModel<?> model) {
        if (!handles(entity, model)) return;
        List<ModelPartTimeline.Slot> slots = ModelPartAnimator.update(entity);
        if (slots.isEmpty()) return;
        Frame frame = FRAMES[depth - 1];
        if (frame.model != null) frame.main.restore();
        frame.model = model;
        frame.slots = slots;
        if (frame.pivots.length < slots.size() * 3) frame.pivots = Arrays.copyOf(frame.pivots, slots.size() * 3);
        editing = true;
        BodyEditFollow body = model instanceof BodyEditFollow follow ? follow : null;
        if (body != null) body.apoli$beforeBodyEdit();
        apply(frame, model, frame.main, true);
        if (body != null) body.apoli$afterBodyEdit();
    }

    public static void copied(EntityModel<?> from, EntityModel<?> to) {
        if (!editing) return;
        Frame frame = FRAMES[depth - 1];
        if (from != frame.model && !frame.holdsCopy(from)) return;
        if (frame.holdsCopy(to) || frame.copyCount == MAX_COPIES) return;
        frame.copies[frame.copyCount++] = to;
    }

    public static void follow(EntityModel<?> model) {
        if (!editing) return;
        Frame frame = FRAMES[depth - 1];
        if (frame.model == model) {
            frame.main.skipAgain();
            return;
        }
        if (frame.following != null || !editable(model) || frame.holdsCopy(model)
            || model instanceof HumanoidModel<?> != frame.model instanceof HumanoidModel<?>
            || posedAlike(frame, model)) {
            return;
        }
        frame.following = model;
        apply(frame, model, frame.follower, false);
    }

    public static void release(EntityModel<?> model) {
        if (!editing) return;
        Frame frame = FRAMES[depth - 1];
        if (frame.following != model) return;
        frame.following = null;
        frame.follower.restore();
    }

    private static boolean posedAlike(Frame frame, EntityModel<?> model) {
        ModelPartIndex main = ModelPartIndex.of(frame.model);
        ModelPartIndex other = ModelPartIndex.of(model);
        for (int i = 0; i < frame.main.size(); i++) {
            if (!frame.main.moved(i)) continue;
            ModelPart edited = frame.main.part(i);
            ModelPart twin = other.named().get(main.keyOf(edited));
            if (twin == null) continue;
            ModelPartLookup.read(edited, POSE, 0);
            if (ModelPartLookup.posedLike(twin, POSE, 0)) return true;
        }
        return false;
    }

    private static void apply(Frame frame, EntityModel<?> model, PartSaves saves, boolean main) {
        ModelPartIndex index = ModelPartIndex.of(model);
        List<ModelPartTimeline.Slot> slots = frame.slots;
        for (int s = 0; s < slots.size(); s++) {
            ModelPartTimeline.Slot slot = slots.get(s);
            if (slot.weight() <= 0.0F || !slot.rendersIn(false)) continue;
            ModelPartTransformation transformation = slot.transformation();
            BodyPart part = transformation.bodyPart(frame.entity);
            if (part.isLayer()) continue;
            int[] tops = index.tops(part);
            switch (transformation.type()) {
                case VISIBLE -> {
                    if (slot.weight() < 0.5F) continue;
                    if (slot.value() == 0.0F) hide(index, tops, index.covered(part), saves);
                    else show(index, tops, index.covered(part), saves);
                }
                case HIDDEN -> {
                    if (slot.weight() >= 0.5F) skip(index, tops, part, slot.value() != 0.0F, saves);
                }
                case REACH -> {
                    if (slot.hasTarget()) reach(index, tops, slot, saves);
                }
                default -> {
                    if (part.isGroup()) {
                        if (main) pivotInto(model, index, part, transformation, frame.pivots, s * 3);
                        group(model, index, tops, slot, saves, frame.pivots, s * 3);
                        continue;
                    }
                    for (int top : tops) {
                        ModelPart member = index.part(top);
                        int saved = saves.keep(member);
                        ModelPartEdits.apply(member, slot, saves.poses(), saved * PoseMath.STRIDE);
                    }
                }
            }
        }
    }

    private static void hide(ModelPartIndex index, int[] tops, boolean[] in, PartSaves saves) {
        for (int top : tops) {
            for (int i = top; i < index.end(top); i++) {
                if (!in[i]) continue;
                ModelPart member = index.part(i);
                saves.skip(saves.keep(member));
                if (index.closed(i, in)) member.visible = false;
                hideCustomChildren(member, saves);
            }
        }
    }

    private static void show(ModelPartIndex index, int[] tops, boolean[] in, PartSaves saves) {
        for (int top : tops) {
            for (int up = index.parent(top); up >= 0; up = index.parent(up)) {
                saves.unhide(saves.keep(index.part(up)));
            }
            for (int i = top; i < index.end(top); i++) {
                if (!in[i]) continue;
                int saved = saves.keep(index.part(i));
                saves.unskip(saved);
                saves.unhide(saved);
            }
            index.part(top).visible = true;
        }
    }

    private static void skip(ModelPartIndex index, int[] tops, BodyPart part, boolean skipped, PartSaves saves) {
        boolean[] in = index.covered(part);
        for (int top : tops) {
            for (int i = top; i < index.end(top); i++) {
                if (!in[i] || i != top && !index.belongsTo(i, part)) continue;
                ModelPart member = index.part(i);
                int saved = saves.keep(member);
                if (!skipped) {
                    saves.unskip(saved);
                    continue;
                }
                saves.skip(saved);
                hideCustomChildren(member, saves);
            }
        }
    }

    private static void hideCustomChildren(ModelPart part, PartSaves saves) {
        if (!EntityModelFeaturesCompat.hasCustomParts()) return;
        for (ModelPart child : EntityModelFeaturesCompat.customChildren(part)) {
            saves.keep(child);
            child.visible = false;
        }
    }

    private static void reach(ModelPartIndex index, int[] tops, ModelPartTimeline.Slot slot, PartSaves saves) {
        float blend = Mth.clamp(slot.value(), 0.0F, 1.0F) * slot.weight();
        for (int top : tops) {
            ModelPart member = index.part(top);
            if (!ModelPartEdits.endPoint(member, END)) continue;
            saves.keep(member);
            boolean nested = readInModel(index, top, member);
            PoseMath.reach(POSE, 0, END[0], END[1], END[2], slot.targetX(), slot.targetY(), slot.targetZ(), blend);
            writeInModel(member, nested);
        }
    }

    private static void group(EntityModel<?> model, ModelPartIndex index, int[] tops, ModelPartTimeline.Slot slot,
                              PartSaves saves, float[] pivots, int at) {
        ModelPartTransformation transformation = slot.transformation();
        boolean baby = model.young && model instanceof AgeableListModel<?>;
        for (int top : tops) {
            ModelPart member = index.part(top);
            saves.keep(member);
            boolean nested = readInModel(index, top, member);
            float value = slot.value();
            float x = pivots[at];
            float y = pivots[at + 1];
            float z = pivots[at + 2];
            if (baby && index.drawnAsHead(top)) {
                AgeableListModelBabyAccessor sizes = (AgeableListModelBabyAccessor) model;
                float share = ModelLimbs.babyBodyScale(sizes) / ModelLimbs.babyHeadScale(sizes);
                if (transformation.type().shifts()) value *= share;
                x *= share;
                y = (y + sizes.apoli$bodyYOffset()) * share - sizes.apoli$babyYHeadOffset();
                z = z * share - sizes.apoli$babyZHeadOffset();
            }
            PoseMath.applyGroup(transformation.type(), POSE, 0, value, slot.weight(),
                transformation.overrideAnimation(), x, y, z);
            writeInModel(member, nested);
        }
    }

    private static void pivotInto(EntityModel<?> model, ModelPartIndex index, BodyPart part,
                                  ModelPartTransformation transformation, float[] pivots, int at) {
        if (model instanceof HumanoidModel<?> humanoid) {
            ModelPartLookup.limbPosesInto(humanoid, LIMBS);
            HumanoidPose.groupPivot(part, transformation, LIMBS, MATRICES, POINT);
        } else if (transformation.pivot().isPresent()) {
            HumanoidPose.groupPivot(part, transformation, LIMBS, MATRICES, POINT);
        } else {
            index.limbs().posesInto(LIMBS);
            ModelLimbs.pointInto(index, LIMBS, part, MATRICES, POINT);
        }
        pivots[at] = POINT[0];
        pivots[at + 1] = POINT[1];
        pivots[at + 2] = POINT[2];
    }

    private static boolean readInModel(ModelPartIndex index, int at, ModelPart member) {
        ModelPartLookup.read(member, POSE, 0);
        if (!index.parentPose(at, ABOVE)) return false;
        PoseMath.compose(ABOVE, 0, POSE, 0, POSE, 0, MATRICES);
        return true;
    }

    private static void writeInModel(ModelPart member, boolean nested) {
        if (nested) PoseMath.relate(ABOVE, 0, POSE, 0, POSE, 0, MATRICES);
        ModelPartLookup.write(POSE, 0, member);
    }
}
