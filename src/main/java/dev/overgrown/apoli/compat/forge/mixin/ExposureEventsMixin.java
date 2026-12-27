package dev.overgrown.apoli.compat.forge.mixin;

import dev.overgrown.apoli.compat.exposure.PictureEvents;
import io.github.mortuusars.exposure.PlatformHelper;
import io.github.mortuusars.exposure.world.camera.capture.CaptureParameters;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import io.github.mortuusars.exposure.world.entity.CameraHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = PlatformHelper.class, remap = false)
public abstract class ExposureEventsMixin {
    @Inject(method = "postModifyEntityInFrameExtraDataEvent", at = @At("HEAD"))
    private static void apoli$onSubject(CameraHolder holder, ItemStack camera, LivingEntity subject, CompoundTag data,
                                        CallbackInfo ci) {
        PictureEvents.onSubject(subject, data);
    }

    @Inject(method = "postModifyFrameExtraDataEvent", at = @At("HEAD"))
    private static void apoli$onCapture(CameraHolder holder, ItemStack camera, CaptureParameters parameters,
                                        List<BlockPos> positions, List<LivingEntity> subjects, CompoundTag data,
                                        CallbackInfo ci) {
        PictureEvents.onCapture(holder, camera, parameters, subjects, data);
    }

    @Inject(method = "postFrameAddedEvent", at = @At("HEAD"))
    private static void apoli$onFrame(CameraHolder holder, ItemStack camera, Frame frame, List<BlockPos> positions,
                                      List<LivingEntity> subjects, CallbackInfo ci) {
        PictureEvents.onFrame(holder, frame, subjects);
    }
}
