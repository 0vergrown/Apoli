package dev.overgrown.apoli.compat.exposure.mixin;

import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.exposure.client.PictureTemplate;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void apoli$hideFromPicture(Entity entity, Frustum frustum, double x, double y, double z,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (ModCompat.EXPOSURE && PictureTemplate.hides(entity)) cir.setReturnValue(false);
    }
}
