package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.access.IndexedModel;
import dev.overgrown.apoli.access.NamedModelPart;
import dev.overgrown.apoli.client.render.model.ExtraModelParts;
import dev.overgrown.apoli.data.BodyAttachments;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.ModelParts;
import dev.overgrown.apoli.data.PoseMath;
import dev.overgrown.apoli.mixin.custom_model.AgeableListModelPartsInvoker;
import dev.overgrown.apoli.mixin.custom_model.ModelPartChildrenAccessor;
import dev.overgrown.apoli.mixin.modelparts.ModelPartCubesAccessor;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public final class ModelPartIndex {
    private static final int[] NONE = new int[0];
    private static final int UNNAMED = -1;
    private static final int[] LIMB_MODELS = {
        BodyPart.HEAD, BodyPart.BODY, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM, BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG
    };
    private static final float[] ANCESTOR = new float[PoseMath.STRIDE];
    private static final double[] MATRICES = new double[PoseMath.MATRICES];

    private final List<ModelPart> parts = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private final Map<String, ModelPart> named = new LinkedHashMap<>();
    private final Map<BodyPart, boolean[]> covered = new IdentityHashMap<>();
    private final Map<BodyPart, int[]> tops = new IdentityHashMap<>();
    private int[] parents = new int[16];
    private int[] defaults = new int[16];
    private int[] ends = new int[16];
    private int[] limbs;
    private int[] attachments;
    private boolean[] adorning;
    private int headsEnd;
    private final boolean[] wanted;
    private final boolean[] holding;
    private final byte[] states;
    private boolean narrowed;
    @Nullable
    private ModelLimbs body;

    public static ModelPartIndex of(EntityModel<?> model) {
        IndexedModel holder = (IndexedModel) model;
        ModelPartIndex known = holder.apoli$partIndex();
        if (known != null) return known;
        ModelPartIndex built = new ModelPartIndex(model);
        holder.apoli$partIndex(built);
        return built;
    }

    private ModelPartIndex(EntityModel<?> model) {
        Set<ModelPart> placed = Collections.newSetFromMap(new IdentityHashMap<>());
        if (model instanceof HierarchicalModel<?> hierarchical) {
            add(hierarchical.root(), null, UNNAMED, 0, placed);
        } else if (model instanceof AgeableListModel<?> ageable) {
            AgeableListModelPartsInvoker lists = (AgeableListModelPartsInvoker) ageable;
            addAll(lists.apoli$headParts(), BodyPart.LIMB_HEAD, placed);
            headsEnd = parts.size();
            addAll(lists.apoli$bodyParts(), BodyPart.LIMB_BODY, placed);
        } else if (model instanceof ListModel<?> list) {
            addAll(list.parts(), BodyPart.LIMB_BODY, placed);
        } else if (model instanceof ExtraModelParts extra) {
            List<ModelPart> found = new ArrayList<>();
            extra.collectExtraParts(found);
            addAll(found, BodyPart.LIMB_BODY, placed);
        }
        if (!(model instanceof HierarchicalModel<?>) && !(model instanceof HumanoidModel<?>)) {
            addAll(declaredParts(model), BodyPart.LIMB_BODY, placed);
        }
        classify();
        int size = parts.size();
        wanted = new boolean[size];
        holding = new boolean[size];
        states = new byte[size];
    }

    private static Map<String, ModelPart> childrenOf(ModelPart part) {
        return ((ModelPartChildrenAccessor) (Object) part).apoli$children();
    }

    static List<ModelPart.Cube> cubesOf(ModelPart part) {
        return ((ModelPartCubesAccessor) (Object) part).apoli$modelCubes();
    }

    private static List<ModelPart> declaredParts(EntityModel<?> model) {
        List<ModelPart> found = new ArrayList<>();
        for (Class<?> type = model.getClass(); type != null && type != EntityModel.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                boolean single = ModelPart.class.isAssignableFrom(field.getType());
                if (!single && field.getType() != ModelPart[].class) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(model);
                    if (value instanceof ModelPart part) found.add(part);
                    else if (value instanceof ModelPart[] several) Collections.addAll(found, several);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        Set<ModelPart> nested = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ModelPart part : found) {
            if (part != null) collectBelow(part, nested);
        }
        found.removeIf(part -> part == null || nested.contains(part));
        return found;
    }

    private static void collectBelow(ModelPart part, Set<ModelPart> out) {
        for (ModelPart child : childrenOf(part).values()) {
            if (out.add(child)) collectBelow(child, out);
        }
    }

    private void addAll(Iterable<ModelPart> found, int limb, Set<ModelPart> placed) {
        for (ModelPart part : found) add(part, ((NamedModelPart) (Object) part).apoli$partName(), UNNAMED, limb, placed);
    }

    private void add(ModelPart part, @Nullable String name, int parent, int limb, Set<ModelPart> placed) {
        if (!placed.add(part)) return;
        int at = parts.size();
        if (at == parents.length) {
            parents = Arrays.copyOf(parents, at * 2);
            defaults = Arrays.copyOf(defaults, at * 2);
            ends = Arrays.copyOf(ends, at * 2);
        }
        parts.add(part);
        keys.add(name);
        parents[at] = parent;
        defaults[at] = limb;
        if (name != null) named.putIfAbsent(ModelParts.normalize(name), part);
        for (Map.Entry<String, ModelPart> child : childrenOf(part).entrySet()) {
            add(child.getValue(), child.getKey(), at, BodyPart.LIMB_BODY, placed);
        }
        ends[at] = parts.size();
    }

    private void classify() {
        int size = parts.size();
        limbs = new int[size];
        attachments = new int[size];
        int[] own = new int[size];
        boolean[] faces = new boolean[size];
        adorning = new boolean[size];
        boolean headed = false;
        for (int i = 0; i < size; i++) {
            PartWords words = PartWords.of(keys.get(i));
            own[i] = words.limb();
            attachments[i] = words.attachment();
            faces[i] = words.face();
            adorning[i] = words.adorns();
            headed |= words.limb() == BodyPart.LIMB_HEAD;
        }
        boolean[] holds = new boolean[size];
        for (int i = size - 1; i >= 0; i--) {
            if (faces[i]) own[i] = headed ? BodyPart.LIMB_HEAD : UNNAMED;
            if (parents[i] >= 0 && (own[i] != UNNAMED || holds[i])) holds[parents[i]] = true;
        }
        for (int i = 0; i < size; i++) {
            int parent = parents[i];
            if (own[i] != UNNAMED) {
                limbs[i] = own[i];
            } else if (parent >= 0 && (limbs[parent] != 0 || attachments[parent] != 0)) {
                limbs[i] = limbs[parent];
                if (attachments[i] == 0) attachments[i] = attachments[parent];
            } else if (!holds[i] || !cubesOf(parts.get(i)).isEmpty()) {
                limbs[i] = defaults[i];
            }
            String name = keys.get(i);
            keys.set(i, name == null ? "" : ModelParts.normalize(name));
        }
    }

    public boolean isEmpty() {
        return parts.isEmpty();
    }

    public int size() {
        return parts.size();
    }

    public ModelPart part(int at) {
        return parts.get(at);
    }

    public int parent(int at) {
        return parents[at];
    }

    public int end(int at) {
        return ends[at];
    }

    @Nullable
    String keyOf(ModelPart part) {
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i) == part) return keys.get(i);
        }
        return null;
    }

    boolean drawnAsHead(int at) {
        return at < headsEnd;
    }

    public Map<String, ModelPart> named() {
        return named;
    }

    public ModelLimbs limbs() {
        if (body == null) body = new ModelLimbs(this);
        return body;
    }

    public boolean[] covered(BodyPart part) {
        boolean[] known = covered.get(part);
        if (known == null) {
            known = cover(part);
            covered.put(part, known);
        }
        return known;
    }

    public int[] tops(BodyPart part) {
        int[] known = tops.get(part);
        if (known == null) {
            known = topsOf(covered(part));
            tops.put(part, known);
        }
        return known;
    }

    int[] topsOfLimb(int limb) {
        boolean[] in = new boolean[parts.size()];
        for (int i = 0; i < in.length; i++) in[i] = (limbs[i] & 1 << limb) != 0;
        return topsOf(in);
    }

    public boolean belongsTo(int at, BodyPart part) {
        if (part.isEverything() || part.attachments() != 0) return true;
        return part.models() != 0 && attachments[at] == 0;
    }

    boolean adorns(int at) {
        return adorning[at];
    }

    boolean onLimb(int at, int limb) {
        return (limbs[at] & 1 << limb) != 0;
    }

    private int[] topsOf(boolean[] in) {
        int count = 0;
        int[] found = new int[in.length];
        for (int i = 0; i < in.length; i++) {
            if (in[i] && (parents[i] < 0 || !in[parents[i]])) found[count++] = i;
        }
        return count == 0 ? NONE : Arrays.copyOf(found, count);
    }

    private boolean[] cover(BodyPart part) {
        boolean[] in = new boolean[parts.size()];
        if (part.isEverything()) {
            Arrays.fill(in, true);
            return in;
        }
        int limb = 0;
        for (int i = 0; i < LIMB_MODELS.length; i++) {
            if ((part.models() & LIMB_MODELS[i]) != 0) limb |= 1 << i;
        }
        int attachment = part.attachments() & ~BodyAttachments.LAYERS;
        boolean any = false;
        for (int i = 0; i < in.length; i++) {
            in[i] = (limbs[i] & limb) != 0 || (attachments[i] & attachment) != 0;
            any |= in[i];
        }
        if (any || part.isLayer()) return in;
        for (int i = 0; i < in.length; i++) {
            in[i] = parents[i] >= 0 && in[parents[i]] || keys.get(i).equals(part.key());
        }
        return in;
    }

    public boolean closed(int at, boolean[] in) {
        for (int i = at; i < ends[at]; i++) {
            if (!in[i]) return false;
        }
        return true;
    }

    public boolean parentPose(int at, float[] out) {
        return poseAbove(at, out, false);
    }

    boolean poseAbove(int at, float[] out, boolean resting) {
        boolean moved = false;
        for (int i = parents[at]; i >= 0; i = parents[i]) {
            readPose(i, ANCESTOR, resting);
            if (!moved) {
                if (still(ANCESTOR)) continue;
                System.arraycopy(ANCESTOR, 0, out, 0, PoseMath.STRIDE);
                moved = true;
                continue;
            }
            PoseMath.compose(ANCESTOR, 0, out, 0, out, 0, MATRICES);
        }
        return moved;
    }

    void modelPose(int at, float[] out, float[] above, boolean resting) {
        readPose(at, out, resting);
        if (poseAbove(at, above, resting)) PoseMath.compose(above, 0, out, 0, out, 0, MATRICES);
    }

    private void readPose(int at, float[] out, boolean resting) {
        ModelPart part = parts.get(at);
        if (!resting) {
            ModelPartLookup.read(part, out, 0);
            return;
        }
        net.minecraft.client.model.geom.PartPose rest = part.getInitialPose();
        PoseMath.reset(out, 0);
        out[PoseMath.X] = rest.x;
        out[PoseMath.Y] = rest.y;
        out[PoseMath.Z] = rest.z;
        out[PoseMath.X_ROT] = rest.xRot;
        out[PoseMath.Y_ROT] = rest.yRot;
        out[PoseMath.Z_ROT] = rest.zRot;
    }

    private static boolean still(float[] pose) {
        for (int i = 0; i < PoseMath.STRIDE; i++) {
            if (pose[i] != (i < PoseMath.X_SCALE ? 0.0F : 1.0F)) return false;
        }
        return true;
    }

    public boolean showOnly(List<BodyPart> bodyParts, @Nullable Entity subject) {
        Arrays.fill(wanted, false);
        Arrays.fill(holding, false);
        for (int p = 0; p < bodyParts.size(); p++) {
            boolean[] in = covered(bodyParts.get(p).sided(subject));
            for (int i = 0; i < in.length; i++) wanted[i] |= in[i];
        }
        boolean any = false;
        for (int i = wanted.length - 1; i >= 0; i--) {
            any |= wanted[i];
            if (parents[i] >= 0 && (wanted[i] || holding[i])) holding[parents[i]] = true;
        }
        if (!any) return false;
        for (int i = 0; i < states.length; i++) {
            ModelPart part = parts.get(i);
            states[i] = (byte) ((part.visible ? 1 : 0) | (part.skipDraw ? 2 : 0));
            if (wanted[i]) continue;
            if (holding[i]) part.skipDraw = true;
            else part.visible = false;
        }
        narrowed = true;
        return true;
    }

    public void showAll() {
        if (!narrowed) return;
        narrowed = false;
        for (int i = 0; i < states.length; i++) {
            ModelPart part = parts.get(i);
            part.visible = (states[i] & 1) != 0;
            part.skipDraw = (states[i] & 2) != 0;
        }
    }
}
