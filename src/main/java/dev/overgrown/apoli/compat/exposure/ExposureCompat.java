package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.fabric.api.event.FrameAddedCallback;
import io.github.mortuusars.exposure.fabric.api.event.ModifyEntityInFrameExtraDataCallback;
import io.github.mortuusars.exposure.fabric.api.event.ModifyFrameExtraDataCallback;

public final class ExposureCompat {
    private ExposureCompat() {}

    public static void init() {
        ModifyEntityInFrameExtraDataCallback.EVENT.register((holder, camera, subject, data) -> {
            PictureEvents.onSubject(subject, data);
            return false;
        });
        ModifyFrameExtraDataCallback.EVENT.register((holder, stack, parameters, positions, subjects, data) ->
            PictureEvents.onCapture(holder, stack, parameters, subjects, data));
        FrameAddedCallback.EVENT.register((holder, camera, frame, positions, subjects) ->
            PictureEvents.onFrame(holder, frame, subjects));
    }
}
