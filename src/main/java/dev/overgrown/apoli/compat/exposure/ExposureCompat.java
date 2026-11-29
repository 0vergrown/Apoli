package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.neoforge.api.event.FrameAddedEvent;
import io.github.mortuusars.exposure.neoforge.api.event.ModifyEntityInFrameDataEvent;
import io.github.mortuusars.exposure.neoforge.api.event.ModifyFrameExtraDataEvent;
import io.github.mortuusars.exposure.util.PointOfView;
import io.github.mortuusars.exposure.world.entity.CameraHolder;
import io.github.mortuusars.exposure.world.item.camera.CameraItem;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.NeoForge;

public final class ExposureCompat {
    private ExposureCompat() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ModifyEntityInFrameDataEvent.class, event ->
            Pictures.addSubject(event.getEntityInFrame(), event.getData()));
        NeoForge.EVENT_BUS.addListener(ModifyFrameExtraDataEvent.class, event -> {
            if (event.getCaptureProperties().projection().isPresent()
                || !(event.getCamera().getItem() instanceof CameraItem camera)) return;
            CameraHolder holder = event.getCameraHolder();
            Entity entity = holder.asHolderEntity();
            PointOfView view = camera.getPointOfView(holder, event.getCamera());
            Pictures.addCenter(entity.level(), view.pos(), view.dir(), entity, event.getData());
            PictureUpdates.save(event.getData(), event.getCaptureProperties());
            event.getCaptureProperties().fov().ifPresent(fov -> PictureLens.of(view.pos(), view.dir(), entity, fov, event.getCaptureProperties().cropFactor())
                .save(event.getData(), event.getEntitiesInFrame()));
        });
        NeoForge.EVENT_BUS.addListener(FrameAddedEvent.class, event ->
            PicturePowers.onPicture(event.getCameraHolder().getExposureAuthorEntity(), event.getEntitiesInFrame(), event.getFrame()));
    }
}
