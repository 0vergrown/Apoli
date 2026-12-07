package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.retexture.DrawContext;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:replace_texture: which entity is being drawn, for bi-entity conditions. */
@OnlyIn(Dist.CLIENT)
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherRetextureMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private <E extends Entity> void apoli$drawing(EntityRenderer<E> renderer, E entity, float yaw, float partialTick,
                                                 PoseStack poseStack, MultiBufferSource buffers, int light, Operation<Void> original) {
        Entity old = DrawContext.pushEntity(entity);
        try {
            original.call(renderer, entity, yaw, partialTick, poseStack, buffers, light);
        } finally {
            DrawContext.popEntity(old);
        }
    }
}
