package dev.overgrown.apoli.mixin.modelparts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.overgrown.apoli.client.render.EditedModels;
import dev.overgrown.apoli.client.render.ModelColorState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.LlamaModel;
import net.minecraft.client.model.RabbitModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({AgeableListModel.class, HierarchicalModel.class, ListModel.class, LlamaModel.class, RabbitModel.class})
@Environment(EnvType.CLIENT)
public abstract class DrawnModelMixin {

    private static final String RENDER = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void apoli$beforeDrawing(PoseStack poseStack, VertexConsumer consumer, int light, int overlay, float red,
                                     float green, float blue, float alpha, CallbackInfo ci) {
        EditedModels.follow((EntityModel<?>) (Object) this);
        ModelColorState.drawing(overlay, red, green, blue, alpha);
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true)
    private VertexConsumer apoli$partByPart(VertexConsumer consumer) {
        return ModelColorState.vertices(consumer);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void apoli$afterDrawing(PoseStack poseStack, VertexConsumer consumer, int light, int overlay, float red,
                                    float green, float blue, float alpha, CallbackInfo ci) {
        EditedModels.release((EntityModel<?>) (Object) this);
    }
}
