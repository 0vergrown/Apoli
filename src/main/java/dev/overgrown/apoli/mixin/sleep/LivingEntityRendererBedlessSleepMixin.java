package dev.overgrown.apoli.mixin.sleep;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.overgrown.apoli.client.render.ScaleRender;
import dev.overgrown.apoli.entity.sleep.BedlessSleep;
import dev.overgrown.apoli.entity.sleep.SleepingBody;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
@Environment(EnvType.CLIENT)
public abstract class LivingEntityRendererBedlessSleepMixin {

    private static final String RENDER = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    private static final String SETUP_ROTATIONS = "setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V";

    @Unique
    private static @Nullable SleepingBody apoli$bedlessBody(LivingEntity entity) {
        return entity.hasPose(Pose.SLEEPING) && BedlessSleep.active(entity) ? SleepingBody.of(entity) : null;
    }

    @ModifyExpressionValue(method = RENDER, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;getBedOrientation()Lnet/minecraft/core/Direction;"))
    private Direction apoli$lieOnGround(Direction orientation, @Local(argsOnly = true) LivingEntity entity,
                                        @Local(argsOnly = true) PoseStack poseStack) {
        SleepingBody body = apoli$bedlessBody(entity);
        if (body == null) return orientation;
        if (body != SleepingBody.BACK) return null;
        poseStack.translate(0.0F, ScaleRender.MATTRESS_DROP, 0.0F);
        return orientation;
    }

    @ModifyExpressionValue(method = SETUP_ROTATIONS, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;hasPose(Lnet/minecraft/world/entity/Pose;)Z"))
    private boolean apoli$keepAnimalsOffTheirBacks(boolean sleeping, @Local(argsOnly = true) LivingEntity entity) {
        if (!sleeping) return false;
        SleepingBody body = apoli$bedlessBody(entity);
        return body == null || body == SleepingBody.BACK;
    }

    @Inject(method = SETUP_ROTATIONS, at = @At("TAIL"))
    private void apoli$lieOnSide(LivingEntity entity, PoseStack poseStack, float bob, float yBodyRot,
                                 float partialTick, CallbackInfo ci) {
        if (apoli$bedlessBody(entity) != SleepingBody.SIDE) return;
        EntityDimensions standing = entity.getDimensions(Pose.STANDING);
        float scale = ScaleRender.modelWidth(entity, partialTick);
        poseStack.translate(standing.height / 2.0F / scale, SleepingBody.lyingHeight(standing) / scale, 0.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
    }
}
