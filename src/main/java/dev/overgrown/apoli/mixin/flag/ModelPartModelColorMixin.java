package dev.overgrown.apoli.mixin.flag;

import dev.overgrown.apoli.access.TintedModelPart;
import dev.overgrown.apoli.client.render.ModelColorState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ModelPart.class, priority = 200)
@OnlyIn(Dist.CLIENT)
public abstract class ModelPartModelColorMixin implements TintedModelPart {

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

    @ModifyVariable(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int apoli$whitenPart(int overlay) {
        float[] tint = apoli$tint;
        return tint == null ? overlay : ModelColorState.overlay(tint, overlay);
    }

    @ModifyVariable(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int apoli$tintPart(int color) {
        float[] tint = apoli$tint;
        return tint == null ? color : ModelColorState.color(tint, color);
    }
}
