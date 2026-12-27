package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.util.PointOfView;
import io.github.mortuusars.exposure.world.camera.capture.CaptureParameters;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.entity.CameraHolder;
import io.github.mortuusars.exposure.world.item.camera.CameraItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class PictureEvents {
    private PictureEvents() {}

    public static void onSubject(LivingEntity subject, CompoundTag data) {
        Pictures.addSubject(subject, data);
    }

    public static void onCapture(CameraHolder holder, ItemStack stack, CaptureParameters parameters,
                                 List<LivingEntity> subjects, CompoundTag data) {
        if (parameters.projection().isPresent() || !(stack.getItem() instanceof CameraItem camera)) return;
        Entity entity = holder.asHolderEntity();
        PointOfView view = camera.getPointOfView(holder, stack);
        Pictures.addCenter(entity.level(), view.pos(), view.dir(), entity, data);
        PictureUpdates.save(data, parameters);
        parameters.fov().ifPresent(fov -> PictureLens.of(view.pos(), view.dir(), entity, fov, parameters.cropFactor())
            .save(data, subjects));
    }

    public static void onFrame(CameraHolder holder, Frame frame, List<LivingEntity> subjects) {
        PicturePowers.onPicture(holder.getExposureAuthorEntity(), subjects, frame);
    }
}
