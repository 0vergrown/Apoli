package dev.overgrown.apoli.compat.exposure.mixin;

import dev.overgrown.apoli.compat.exposure.client.PictureCamera;
import dev.overgrown.apoli.compat.exposure.client.PictureView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Camera.class, priority = 2000)
public abstract class CameraMixin implements PictureCamera {

    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Override
    public void apoli$place(Vec3 pos, float yaw, float pitch, boolean detached) {
        setRotation(yaw, pitch);
        setPosition(pos);
        this.detached = detached;
    }

    @Inject(method = "setup", at = @At("RETURN"))
    private void apoli$pictureView(BlockGetter level, Entity entity, boolean detached, boolean reversed, float partialTick,
                                   CallbackInfo ci) {
        PictureView view = PictureView.active();
        if (view == null) return;
        setRotation(view.yaw(), view.pitch());
        setPosition(view.pos());
        this.detached = true;
    }
}
