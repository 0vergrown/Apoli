package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.access.TintedModelPart;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.power.builtin.ModelColorPower;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@OnlyIn(Dist.CLIENT)
final class PartTints {
    static final int STRIDE = 5;
    static final int FROM_BASE = 5;

    private static final List<ModelPart> FOUND = new ArrayList<>(8);
    private static final float[] TINT = new float[STRIDE];
    private static float[] nodes = new float[STRIDE * 32];

    private ModelPart[] parts = new ModelPart[8];
    private float[][] tints = new float[8][];
    private int count;
    private boolean nested;

    boolean nested() {
        return nested;
    }

    void clear() {
        for (int i = 0; i < count; i++) {
            on(parts[i], null);
            parts[i] = null;
        }
        count = 0;
        nested = false;
    }

    void suspend() {
        for (int i = 0; i < count; i++) on(parts[i], null);
    }

    void resume() {
        for (int i = 0; i < count; i++) on(parts[i], tints[i]);
    }

    void fill(Entity entity, HumanoidModel<?> model, List<ModelColorPower.PartColor> partColors,
              @Nullable ModelPart onlyA, @Nullable ModelPart onlyB) {
        for (int i = 0; i < partColors.size(); i++) {
            ModelColorPower.PartColor partColor = partColors.get(i);
            FOUND.clear();
            ModelPartLookup.resolveInto(model, partColor.part().sided(entity), FOUND);
            if (FOUND.isEmpty()) continue;
            partColor.tint().resolve(entity, TINT);
            for (int p = 0; p < FOUND.size(); p++) {
                ModelPart part = FOUND.get(p);
                if (onlyA != null && part != onlyA && part != onlyB) continue;
                multiply(part, TINT);
            }
        }
        FOUND.clear();
    }

    void fill(Entity entity, ModelPartIndex index, List<ModelColorPower.PartColor> partColors) {
        int size = index.size();
        if (nodes.length < size * STRIDE) nodes = new float[size * STRIDE];
        for (int i = 0; i < size; i++) identity(nodes, i * STRIDE);
        for (int c = 0; c < partColors.size(); c++) {
            BodyPart part = partColors.get(c).part().sided(entity);
            if (part.isLayer()) continue;
            boolean[] in = index.covered(part);
            partColors.get(c).tint().resolve(entity, TINT);
            for (int i = 0; i < size; i++) {
                if (in[i]) multiply(nodes, i * STRIDE, TINT);
            }
        }
        for (int i = 0; i < size; i++) {
            int parent = index.parent(i);
            if (parent < 0 ? isIdentity(nodes, i * STRIDE) : same(nodes, i * STRIDE, parent * STRIDE)) continue;
            float[] tint = entry(index.part(i));
            System.arraycopy(nodes, i * STRIDE, tint, 0, STRIDE);
            if (parent < 0) continue;
            tint[FROM_BASE] = 1F;
            nested = true;
        }
    }

    void multiply(ModelPart part, float[] tint) {
        multiply(entry(part), 0, tint);
    }

    void attach(ModelPart part, float[] colours, int at) {
        System.arraycopy(colours, at, entry(part), 0, STRIDE);
    }

    private float[] entry(ModelPart part) {
        float[] known = ((TintedModelPart) (Object) part).apoli$tint();
        if (known != null) return known;
        if (count == parts.length) {
            parts = Arrays.copyOf(parts, count * 2);
            tints = Arrays.copyOf(tints, count * 2);
        }
        float[] tint = tints[count];
        if (tint == null) {
            tint = new float[STRIDE + 1];
            tints[count] = tint;
        }
        identity(tint, 0);
        tint[FROM_BASE] = 0F;
        parts[count++] = part;
        on(part, tint);
        return tint;
    }

    private static void on(ModelPart part, @Nullable float[] tint) {
        ((TintedModelPart) (Object) part).apoli$tint(tint);
    }

    private static void multiply(float[] tint, int at, float[] by) {
        tint[at] *= by[0];
        tint[at + 1] *= by[1];
        tint[at + 2] *= by[2];
        tint[at + 3] *= by[3];
        tint[at + 4] = Math.max(tint[at + 4], by[4]);
    }

    private static void identity(float[] tint, int at) {
        tint[at] = 1F;
        tint[at + 1] = 1F;
        tint[at + 2] = 1F;
        tint[at + 3] = 1F;
        tint[at + 4] = 0F;
    }

    private static boolean isIdentity(float[] tint, int at) {
        return tint[at] == 1F && tint[at + 1] == 1F && tint[at + 2] == 1F && tint[at + 3] == 1F && tint[at + 4] == 0F;
    }

    private static boolean same(float[] tints, int a, int b) {
        for (int i = 0; i < STRIDE; i++) {
            if (tints[a + i] != tints[b + i]) return false;
        }
        return true;
    }
}
