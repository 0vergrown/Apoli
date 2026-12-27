package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.client.render.model.ExtraModelParts;
import dev.overgrown.apoli.mixin.custom_model.AgeableListModelPartsInvoker;
import dev.overgrown.apoli.mixin.custom_model.ModelPartChildrenAccessor;
import dev.overgrown.apoli.mixin.modelparts.ModelPartCubesAccessor;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class PartInflation {
    private static final int STRIDE = 6;
    private static final ThreadLocal<PartInflation> LOCAL = ThreadLocal.withInitial(PartInflation::new);

    private final List<ModelPart> extraParts = new ArrayList<>(4);
    private final Quaternionf turn = new Quaternionf();
    private final Vector3f shift = new Vector3f();
    private ModelPart[] parts = new ModelPart[32];
    private float[] saved = new float[32 * STRIDE];
    private int count;

    private PartInflation() {}

    public static PartInflation get() {
        return LOCAL.get();
    }

    public boolean inflate(EntityModel<?> model, float scale) {
        if (!(scale > 0.0F)) return false;
        if (model instanceof HierarchicalModel<?> hierarchical) {
            grow(hierarchical.root(), scale, false, 0.0F, 0.0F, 0.0F);
        } else if (model instanceof AgeableListModel<?> ageable) {
            AgeableListModelPartsInvoker invoker = (AgeableListModelPartsInvoker) ageable;
            growAll(invoker.apoli$headParts(), scale);
            growAll(invoker.apoli$bodyParts(), scale);
        } else if (model instanceof ListModel<?> list) {
            growAll(list.parts(), scale);
        } else if (model instanceof ExtraModelParts extra) {
            extra.collectExtraParts(extraParts);
            growAll(extraParts, scale);
            extraParts.clear();
        }
        return count > 0;
    }

    public boolean inflate(ModelPart part, float scale) {
        if (!(scale > 0.0F)) return false;
        grow(part, scale, false, 0.0F, 0.0F, 0.0F);
        return count > 0;
    }

    public void restore() {
        for (int i = count - 1; i >= 0; i--) {
            ModelPart part = parts[i];
            int at = i * STRIDE;
            part.x = saved[at];
            part.y = saved[at + 1];
            part.z = saved[at + 2];
            part.xScale = saved[at + 3];
            part.yScale = saved[at + 4];
            part.zScale = saved[at + 5];
            parts[i] = null;
        }
        count = 0;
    }

    private void growAll(Iterable<ModelPart> top, float scale) {
        for (ModelPart part : top) grow(part, scale, false, 0.0F, 0.0F, 0.0F);
    }

    private void grow(ModelPart part, float scale, boolean parentGrown, float parentX, float parentY, float parentZ) {
        if (!part.visible) return;
        save(part);
        List<ModelPart.Cube> cubes = ((ModelPartCubesAccessor) (Object) part).apoli$modelCubes();
        boolean grown = !part.skipDraw && !cubes.isEmpty();
        float x = 0.0F;
        float y = 0.0F;
        float z = 0.0F;
        if (grown) {
            float minX = Float.POSITIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float minZ = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            float maxZ = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < cubes.size(); i++) {
                ModelPart.Cube cube = cubes.get(i);
                minX = Math.min(minX, cube.minX);
                minY = Math.min(minY, cube.minY);
                minZ = Math.min(minZ, cube.minZ);
                maxX = Math.max(maxX, cube.maxX);
                maxY = Math.max(maxY, cube.maxY);
                maxZ = Math.max(maxZ, cube.maxZ);
            }
            float half = (1.0F - scale) * 0.5F;
            x = (minX + maxX) * half;
            y = (minY + maxY) * half;
            z = (minZ + maxZ) * half;
            shift.set(x * part.xScale, y * part.yScale, z * part.zScale);
            if (part.xRot != 0.0F || part.yRot != 0.0F || part.zRot != 0.0F) {
                shift.rotate(turn.rotationZYX(part.zRot, part.yRot, part.xRot));
            }
            part.x += shift.x;
            part.y += shift.y;
            part.z += shift.z;
            part.xScale *= scale;
            part.yScale *= scale;
            part.zScale *= scale;
        }
        if (parentGrown) {
            part.x = (part.x - parentX) / scale;
            part.y = (part.y - parentY) / scale;
            part.z = (part.z - parentZ) / scale;
            part.xScale /= scale;
            part.yScale /= scale;
            part.zScale /= scale;
        }
        Map<String, ModelPart> children = ((ModelPartChildrenAccessor) (Object) part).apoli$children();
        if (children.isEmpty()) return;
        for (ModelPart child : children.values()) grow(child, scale, grown, x, y, z);
    }

    private void save(ModelPart part) {
        if (count == parts.length) {
            parts = Arrays.copyOf(parts, count * 2);
            saved = Arrays.copyOf(saved, count * 2 * STRIDE);
        }
        int at = count * STRIDE;
        parts[count++] = part;
        saved[at] = part.x;
        saved[at + 1] = part.y;
        saved[at + 2] = part.z;
        saved[at + 3] = part.xScale;
        saved[at + 4] = part.yScale;
        saved[at + 5] = part.zScale;
    }
}
