package dev.overgrown.apoli.compat.exposure.mixin;

import dev.overgrown.apoli.compat.exposure.PictureConfigs;
import dev.overgrown.apoli.compat.exposure.PicturePowers;
import io.github.mortuusars.exposure.util.PointOfView;
import io.github.mortuusars.exposure.world.camera.frame.EntitiesInFrame;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Desc;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = EntitiesInFrame.class, remap = false)
public abstract class EntitiesInFrameMixin {

    @Inject(target = @Desc(value = "get", args = {Entity.class, PointOfView.class, double.class}, ret = List.class),
        at = @At("RETURN"), cancellable = true)
    private static void apoli$preventPicture(Entity holder, PointOfView view, double fov,
                                             CallbackInfoReturnable<List<LivingEntity>> cir) {
        List<LivingEntity> subjects = cir.getReturnValue();
        List<LivingEntity> shown = subjects.stream()
            .filter(subject -> !PicturePowers.prevents(subject, holder, PictureConfigs.Prevent::subject)).toList();
        if (shown.size() != subjects.size()) cir.setReturnValue(shown);
    }
}
