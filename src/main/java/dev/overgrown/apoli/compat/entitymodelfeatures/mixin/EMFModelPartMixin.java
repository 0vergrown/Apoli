package dev.overgrown.apoli.compat.entitymodelfeatures.mixin;

import dev.overgrown.apoli.access.TintedModelPart;
import dev.overgrown.apoli.client.render.ModelColorState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "traben.entity_model_features.models.parts.EMFModelPart", priority = 200, remap = false)
@Environment(EnvType.CLIENT)
public abstract class EMFModelPartMixin {

    private static final String RENDER = "method_22699";

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int apoli$whitenPart(int overlay) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? overlay : ModelColorState.overlay(tint, overlay);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float apoli$tintRed(float value) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? value : ModelColorState.channel(tint, 0, value);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float apoli$tintGreen(float value) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? value : ModelColorState.channel(tint, 1, value);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float apoli$tintBlue(float value) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? value : ModelColorState.channel(tint, 2, value);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float apoli$tintAlpha(float value) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? value : ModelColorState.channel(tint, 3, value);
    }
}
