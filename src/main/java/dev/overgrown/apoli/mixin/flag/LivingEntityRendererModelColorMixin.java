package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.render.DepthWritingRenderTypes;
import dev.overgrown.apoli.client.render.LevelRenderPass;
import dev.overgrown.apoli.client.render.ModelColorState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(LivingEntityRenderer.class)
@Environment(EnvType.CLIENT)
public abstract class LivingEntityRendererModelColorMixin {

    private static final String RENDER = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";
    private static final String RENDER_TO_BUFFER = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void apoli$beginModelColor(LivingEntity entity, float entityYaw, float partialTick,
                                       PoseStack pose, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        ModelColorState.begin(entity, ((LivingEntityRenderer<?, ?>) (Object) this).getModel());
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void apoli$endModelColor(LivingEntity entity, float entityYaw, float partialTick,
                                     PoseStack pose, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        ModelColorState.end();
    }

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE", target = RENDER_TO_BUFFER), index = 3)
    private int apoli$whitenModel(int overlay) {
        return ModelColorState.whitens() ? ModelColorState.whitened(overlay) : overlay;
    }

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE", target = RENDER_TO_BUFFER), index = 4)
    private float apoli$tintRed(float red) {
        float[] tint = ModelColorState.tint();
        return tint == null ? red : red * tint[0];
    }

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE", target = RENDER_TO_BUFFER), index = 5)
    private float apoli$tintGreen(float green) {
        float[] tint = ModelColorState.tint();
        return tint == null ? green : green * tint[1];
    }

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE", target = RENDER_TO_BUFFER), index = 6)
    private float apoli$tintBlue(float blue) {
        float[] tint = ModelColorState.tint();
        return tint == null ? blue : blue * tint[2];
    }

    @ModifyArg(method = RENDER, at = @At(value = "INVOKE", target = RENDER_TO_BUFFER), index = 7)
    private float apoli$tintAlpha(float alpha) {
        float[] tint = ModelColorState.tint();
        return tint == null ? alpha : alpha * tint[3];
    }

    @ModifyReturnValue(method = "getRenderType", at = @At("RETURN"))
    private RenderType apoli$translucentModel(RenderType original, LivingEntity entity, boolean isVisible,
                                              boolean isInvisibleToPlayer, boolean glowing) {
        if (!isVisible || isInvisibleToPlayer || ModelColorState.minAlpha(entity) >= 0.999f) return original;
        @SuppressWarnings("unchecked")
        LivingEntityRenderer<LivingEntity, ?> self = (LivingEntityRenderer<LivingEntity, ?>) (Object) this;
        ResourceLocation texture = self.getTextureLocation(entity);
        if (ModelColorState.whitening(entity)) return DepthWritingRenderTypes.whitened(texture, LevelRenderPass.active());
        return LevelRenderPass.active() ? RenderType.itemEntityTranslucentCull(texture) : RenderType.entityTranslucentCull(texture);
    }
}
