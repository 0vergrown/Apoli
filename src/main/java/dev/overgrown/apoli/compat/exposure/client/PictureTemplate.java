package dev.overgrown.apoli.compat.exposure.client;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.compat.exposure.PictureConfigs;
import dev.overgrown.apoli.compat.exposure.PicturePowers;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.compat.exposure.mixin.ExposureStoreAccessor;
import io.github.mortuusars.exposure.ExposureClient;
import io.github.mortuusars.exposure.client.capture.Capture;
import io.github.mortuusars.exposure.client.capture.action.CaptureAction;
import io.github.mortuusars.exposure.client.capture.palettizer.Palettizer;
import io.github.mortuusars.exposure.client.capture.saving.ExposureUploader;
import io.github.mortuusars.exposure.client.capture.task.BackgroundScreenshotCaptureTask;
import io.github.mortuusars.exposure.client.capture.template.CaptureTemplate;
import io.github.mortuusars.exposure.client.capture.template.CaptureTemplates;
import io.github.mortuusars.exposure.data.ColorPalette;
import io.github.mortuusars.exposure.util.cycles.task.EmptyTask;
import io.github.mortuusars.exposure.util.cycles.task.Task;
import io.github.mortuusars.exposure.world.camera.capture.CaptureParameters;
import io.github.mortuusars.exposure.world.level.storage.ExposureData;
import io.github.mortuusars.exposure.world.level.storage.RequestedExposureStatus;
import io.github.mortuusars.exposure.world.level.storage.RequestedPalettedExposure;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public final class PictureTemplate implements CaptureTemplate {
    private static final double NEAR = 8.0;
    private static final int NEAR_TICKS = 4;
    private static final int FAR_TICKS = 40;
    private static final double VERY_FAR = 96.0;
    private static final int NEAR_DRAW_INTERVAL = 2;
    private static final int FAR_DRAW_INTERVAL = 5;

    public static void register() {
        CaptureTemplates.register(Pictures.TEMPLATE, new PictureTemplate());
    }

    public static boolean hides(Entity entity) {
        if (PictureView.hides(entity.getId())) return true;
        return BackgroundScreenshotCaptureTask.isCapturing()
            && PicturePowers.prevents(entity, Minecraft.getInstance().player, PictureConfigs.Prevent::hide);
    }

    @Override
    public Task<?> createTask(CaptureParameters parameters) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return new EmptyTask<>();
        CompoundTag tag = parameters.extraData().getCompound(Pictures.VIEW);
        Entity entity = tag.contains("entity") ? minecraft.level.getEntity(tag.getInt("entity")) : minecraft.player;
        if (entity == null) return new EmptyTask<>();
        PictureView view = tag.contains("x")
            ? new PictureView(new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")), tag.getFloat("yaw"),
                tag.getFloat("pitch"))
            : null;
        Set<Integer> hidden = Arrays.stream(tag.getIntArray("hidden")).boxed().collect(Collectors.toSet());

        Holder<ColorPalette> palette = getColorPalette(parameters);
        return Capture.of(Capture.screenshot(),
                CaptureAction.setCameraEntity(entity),
                CaptureAction.forceCamera(CameraType.FIRST_PERSON),
                CaptureAction.optional(parameters.fov(), CaptureAction::setFov),
                CaptureAction.setFilter(parameters.filter()),
                CaptureAction.hideGui(),
                CaptureAction.disablePostEffect(),
                CaptureAction.optional(parameters.getFlash(), () -> CaptureAction.flash(entity)),
                new ViewAction(view, hidden, tag.getBoolean(Pictures.UPDATE)))
            .handleErrorAndGetResult(error -> Apoli.LOGGER.error("[Apoli] Could not take a picture: {}",
                error.technical().getString()))
            .thenAsync(applyEffectsToImage(parameters))
            .thenAsync(Palettizer.fromDitherMode(parameters.filmProperties().ditherMode()).palettizeAndClose(palette.value()))
            .thenAsync(convertToExposureData(palette, createExposureTag(parameters, false)))
            .acceptAsync(image -> upload(parameters.exposureId(), image, tag.getBoolean(Pictures.UPDATE)));
    }

    private static void upload(String id, ExposureData image, boolean update) {
        if (!update) {
            ExposureUploader.upload(id, image);
            return;
        }
        Minecraft.getInstance().execute(() -> {
            RequestedPalettedExposure shown = ((ExposureStoreAccessor) ExposureClient.exposureStore()).apoli$exposures().get(id);
            boolean unchanged = shown != null && shown.is(RequestedExposureStatus.SUCCESS)
                && shown.getData().filter(data -> same(data, image)).isPresent();
            if (!unchanged || !PictureClicks.sendUnchanged(id)) ExposureUploader.upload(id, image);
        });
    }

    private static boolean same(ExposureData shown, ExposureData image) {
        return shown.getWidth() == image.getWidth() && shown.getPaletteId().equals(image.getPaletteId())
            && Arrays.equals(shown.getPixels(), image.getPixels());
    }

    private static final class ViewAction implements CaptureAction {
        private final @Nullable PictureView view;
        private final Set<Integer> hidden;
        private final boolean update;
        private int ticks;
        private int drawInterval = 1;
        private final PictureDraw draw = new PictureDraw();

        private ViewAction(@Nullable PictureView view, Set<Integer> hidden, boolean update) {
            this.view = view;
            this.hidden = hidden;
            this.update = update;
        }

        @Override
        public int requiredDelayTicks() {
            Entity camera = Minecraft.getInstance().getCameraEntity();
            if (view == null || camera == null || ExposureClient.shouldUseDirectCapture()) return 0;
            double distance = camera.getEyePosition().distanceTo(view.pos());
            drawInterval = !update || distance > VERY_FAR ? 1 : distance <= NEAR ? NEAR_DRAW_INTERVAL : FAR_DRAW_INTERVAL;
            return distance <= NEAR ? NEAR_TICKS : FAR_TICKS;
        }

        // Draws the view first, so the terrain in it has time to load. An update was drawn before, so it needs less.
        @Override
        public void delayTick(int left) {
            if (ticks++ % drawInterval != 0) return;
            if (view == null || ExposureClient.shouldUseDirectCapture()) return;
            begin();
            try {
                new BackgroundScreenshotCaptureTask().execute().thenAccept(result -> {
                    if (result.isSuccessful()) result.unwrap().close();
                });
            } finally {
                end();
            }
        }

        @Override
        public void beforeCapture() {
            begin();
        }

        @Override
        public void afterCapture() {
            end();
        }

        private void begin() {
            if (view != null) draw.begin();
            PictureView.begin(view, hidden);
        }

        private void end() {
            PictureView.end();
            if (view != null) draw.end();
        }
    }
}
