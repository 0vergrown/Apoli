package dev.overgrown.apoli.compat.entitymodelfeatures.mixin;

import dev.overgrown.apoli.access.TintedModelPart;
import dev.overgrown.apoli.client.render.ModelColorState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "traben.entity_model_features.models.parts.EMFModelPart", priority = 200, remap = false)
@OnlyIn(Dist.CLIENT)
public abstract class EMFModelPartMixin {

    private static final String RENDER = "render";

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int apoli$whitenPart(int overlay) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? overlay : ModelColorState.overlay(tint, overlay);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int apoli$tintPart(int color) {
        float[] tint = ((TintedModelPart) this).apoli$tint();
        return tint == null ? color : ModelColorState.color(tint, color);
    }
}
