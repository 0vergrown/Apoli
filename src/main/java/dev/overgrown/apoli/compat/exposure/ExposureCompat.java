package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.fabric.api.event.FrameAddedCallback;
import io.github.mortuusars.exposure.fabric.api.event.ModifyEntityInFrameExtraDataCallback;
import io.github.mortuusars.exposure.fabric.api.event.ModifyFrameExtraDataCallback;
import io.github.mortuusars.exposure.util.PointOfView;
import io.github.mortuusars.exposure.world.item.camera.CameraItem;
import net.minecraft.world.entity.Entity;

public final class ExposureCompat {
    private ExposureCompat() {}

    public static void init() {
        ModifyEntityInFrameExtraDataCallback.EVENT.register((holder, camera, subject, data) -> {
            Pictures.addSubject(subject, data);
            return false;
        });
        ModifyFrameExtraDataCallback.EVENT.register((holder, stack, parameters, positions, subjects, data) -> {
            if (parameters.projection().isPresent() || !(stack.getItem() instanceof CameraItem camera)) return;
            Entity entity = holder.asHolderEntity();
            PointOfView view = camera.getPointOfView(holder, stack);
            Pictures.addCenter(entity.level(), view.pos(), view.dir(), entity, data);
            PictureUpdates.save(data, parameters);
            parameters.fov().ifPresent(fov -> PictureLens.of(view.pos(), view.dir(), entity, fov, parameters.cropFactor())
                .save(data, subjects));
        });
        FrameAddedCallback.EVENT.register((holder, camera, frame, positions, subjects) ->
            PicturePowers.onPicture(holder.getExposureAuthorEntity(), subjects, frame));
    }
}
