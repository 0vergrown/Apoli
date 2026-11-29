package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

// Where a picture's camera was and how much it saw, to find what is at a point of the picture.
// Points go from 0, 0 at the top left to 1, 1 at the bottom right.
public record PictureLens(Vec3 eye, float yaw, float pitch, double size) {
    private static final String LENS = "apoli_lens";
    private static final String SUBJECTS = "apoli_subjects";
    private static final double CLOSEST = 0.05;
    private static final float SMALLEST = 0.02F;

    public record Subject(UUID id, float left, float top, float right, float bottom, float distance) {
        public boolean contains(double x, double y) {
            return x >= left && x <= right && y >= top && y <= bottom;
        }
    }

    public static PictureLens of(Vec3 eye, float yaw, float pitch, double fov, double crop) {
        return new PictureLens(eye, yaw, pitch, Math.tan(Math.toRadians(fov) / 2.0) * crop);
    }

    public static PictureLens of(Vec3 eye, Vec3 direction, Entity camera, double fov, double crop) {
        double horizontal = direction.horizontalDistance();
        float yaw = horizontal < 0.001 ? camera.getYRot() : (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(direction.y, horizontal) * Mth.RAD_TO_DEG);
        return of(eye, yaw, pitch, fov, crop);
    }

    public static @Nullable PictureLens of(Frame frame) {
        CompoundTag data = frame.extraData();
        if (!data.contains(LENS, Tag.TAG_COMPOUND)) return null;
        CompoundTag tag = data.getCompound(LENS);
        return new PictureLens(new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")),
            tag.getFloat("yaw"), tag.getFloat("pitch"), tag.getDouble("size"));
    }

    public static List<Subject> subjects(Frame frame) {
        List<Subject> subjects = new ArrayList<>();
        for (Tag entry : frame.extraData().getList(SUBJECTS, Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) entry;
            if (tag.hasUUID("id")) subjects.add(new Subject(tag.getUUID("id"), tag.getFloat("left"), tag.getFloat("top"),
                tag.getFloat("right"), tag.getFloat("bottom"), tag.getFloat("distance")));
        }
        subjects.sort(Comparator.comparingDouble(Subject::distance));
        return subjects;
    }

    public double fov() {
        return Math.toDegrees(Math.atan(size)) * 2.0;
    }

    public void save(CompoundTag data, List<? extends Entity> subjects) {
        CompoundTag lens = new CompoundTag();
        lens.putDouble("x", eye.x);
        lens.putDouble("y", eye.y);
        lens.putDouble("z", eye.z);
        lens.putFloat("yaw", yaw);
        lens.putFloat("pitch", pitch);
        lens.putDouble("size", size);
        data.put(LENS, lens);
        ListTag list = new ListTag();
        for (Entity entity : subjects) {
            if (list.size() >= Pictures.MAX_SUBJECTS) break;
            Subject subject = subject(entity);
            if (subject == null) continue;
            CompoundTag tag = new CompoundTag();
            tag.putUUID("id", subject.id());
            tag.putFloat("left", subject.left());
            tag.putFloat("top", subject.top());
            tag.putFloat("right", subject.right());
            tag.putFloat("bottom", subject.bottom());
            tag.putFloat("distance", subject.distance());
            list.add(tag);
        }
        data.put(SUBJECTS, list);
    }

    public Vec3 forward() {
        return Vec3.directionFromRotation(pitch, yaw);
    }

    private Vec3 up() {
        return Vec3.directionFromRotation(pitch - 90.0F, yaw);
    }

    public Vec3 direction(double x, double y) {
        Vec3 forward = forward();
        Vec3 up = up();
        return forward.add(forward.cross(up).scale((x * 2.0 - 1.0) * size)).add(up.scale((1.0 - y * 2.0) * size)).normalize();
    }

    public double depth(Vec3 pos) {
        return pos.subtract(eye).dot(forward());
    }

    private @Nullable Subject subject(Entity entity) {
        AABB box = entity.getBoundingBox();
        Vec3 forward = forward();
        Vec3 up = up();
        Vec3 right = forward.cross(up);
        double left = Double.MAX_VALUE, top = Double.MAX_VALUE, end = -Double.MAX_VALUE, bottom = -Double.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 to = new Vec3((corner & 1) == 0 ? box.minX : box.maxX, (corner & 2) == 0 ? box.minY : box.maxY,
                (corner & 4) == 0 ? box.minZ : box.maxZ).subtract(eye);
            double depth = Math.max(CLOSEST, to.dot(forward)) * size;
            double x = (to.dot(right) / depth + 1.0) / 2.0;
            double y = (1.0 - to.dot(up) / depth) / 2.0;
            left = Math.min(left, x);
            top = Math.min(top, y);
            end = Math.max(end, x);
            bottom = Math.max(bottom, y);
        }
        if (end < 0.0 || left > 1.0 || bottom < 0.0 || top > 1.0) return null;
        double wider = Math.max(0.0, SMALLEST - (end - left)) / 2.0;
        double taller = Math.max(0.0, SMALLEST - (bottom - top)) / 2.0;
        return new Subject(entity.getUUID(), (float) Math.max(0.0, left - wider), (float) Math.max(0.0, top - taller),
            (float) Math.min(1.0, end + wider), (float) Math.min(1.0, bottom + taller), (float) depth(box.getCenter()));
    }
}
