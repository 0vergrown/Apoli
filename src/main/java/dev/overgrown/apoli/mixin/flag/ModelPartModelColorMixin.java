package dev.overgrown.apoli.mixin.flag;

import dev.overgrown.apoli.access.TintedModelPart;
import dev.overgrown.apoli.client.render.ModelColorState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ModelPart.class, priority = 200)
@Environment(EnvType.CLIENT)
public abstract class ModelPartModelColorMixin implements TintedModelPart {

    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V";

    @Unique
    @Nullable
    private float[] apoli$tint;

    @Override
    @Nullable
    public float[] apoli$tint() {
        return apoli$tint;
    }

    @Override
    public void apoli$tint(@Nullable float[] tint) {
        this.apoli$tint = tint;
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int apoli$whitenPart(int overlay) {
        float[] tint = apoli$tint;
        return tint == null ? overlay : ModelColorState.overlay(tint, overlay);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float apoli$tintRed(float value) {
        float[] tint = apoli$tint;
        return tint == null ? value : ModelColorState.channel(tint, 0, value);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float apoli$tintGreen(float value) {
        float[] tint = apoli$tint;
        return tint == null ? value : ModelColorState.channel(tint, 1, value);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float apoli$tintBlue(float value) {
        float[] tint = apoli$tint;
        return tint == null ? value : ModelColorState.channel(tint, 2, value);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float apoli$tintAlpha(float value) {
        float[] tint = apoli$tint;
        return tint == null ? value : ModelColorState.channel(tint, 3, value);
    }
}
