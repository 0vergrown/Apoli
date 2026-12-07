package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.retexture.DrawContext;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:replace_texture: which placed block entity is being drawn, for block conditions. */
@OnlyIn(Dist.CLIENT)
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherRetextureMixin {
    @WrapOperation(method = "setupAndRender", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private static <T extends BlockEntity> void apoli$drawing(BlockEntityRenderer<T> renderer, T blockEntity, float partialTick,
                                                             PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
                                                             Operation<Void> original) {
        Object[] old = DrawContext.pushBlock(blockEntity.getBlockState(), blockEntity.getBlockPos());
        try {
            original.call(renderer, blockEntity, partialTick, poseStack, buffers, light, overlay);
        } finally {
            DrawContext.popBlock(old);
        }
    }
}
