package dev.overgrown.apoli.mixin.scale;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.client.render.FeatureRenderers;
import dev.overgrown.apoli.client.render.FirstPersonHeldItem;
import dev.overgrown.apoli.client.render.LayerEdits;
import dev.overgrown.apoli.client.render.LayerTints;
import dev.overgrown.apoli.client.render.ScaleRender;
import dev.overgrown.apoli.data.BodyAttachments;
import dev.overgrown.apoli.power.builtin.PreventFeatureRenderPower;
import dev.overgrown.apoli.scale.ScaleType;
import dev.overgrown.apoli.scale.ScaleTypes;
import dev.overgrown.apoli.scale.Scales;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.jetbrains.annotations.Nullable;

@Mixin(ItemRenderer.class)
@OnlyIn(Dist.CLIENT)
public abstract class ItemRendererScaleMixin {

    @Unique
    private static boolean apoli$scalable(LivingEntity entity, ItemStack stack, ItemDisplayContext context) {
        if (ScaleRender.inDoll()) return false;
        if (context == ItemDisplayContext.HEAD
            && entity.getMainHandItem() != stack && entity.getOffhandItem() != stack) {
            return false;
        }
        return !Scales.untouched(entity);
    }

    @Unique
    private static ScaleType apoli$handScale(LivingEntity entity, ItemStack stack, boolean leftHand) {
        if (stack == entity.getOffhandItem()) return ScaleTypes.HELD_ITEM_OFFHAND;
        if (stack == entity.getMainHandItem()) return ScaleTypes.HELD_ITEM_MAINHAND;
        return leftHand == (entity.getMainArm() == HumanoidArm.LEFT)
            ? ScaleTypes.HELD_ITEM_MAINHAND
            : ScaleTypes.HELD_ITEM_OFFHAND;
    }

    @Unique
    private static boolean apoli$inHand(ItemDisplayContext context) {
        return context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            || context.firstPerson();
    }

    @WrapMethod(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V")
    private void apoli$renderHeldItem(@Nullable LivingEntity entity, ItemStack stack, ItemDisplayContext context,
                                      boolean leftHand, PoseStack poseStack, MultiBufferSource buffers,
                                      @Nullable Level level, int light, int overlay, int seed, Operation<Void> original) {
        if (entity == null || stack.isEmpty()) {
            original.call(entity, stack, context, leftHand, poseStack, buffers, level, light, overlay, seed);
            return;
        }
        int edits = LayerEdits.NONE;
        MultiBufferSource drawn = buffers;
        if (apoli$inHand(context)) {
            boolean firstPerson = context.firstPerson() || FirstPersonHeldItem.drawing();
            Entity source = ClientDisguiseManager.powerSource(entity);
            if (!firstPerson && PreventFeatureRenderPower.prevents(source,
                FeatureRenderers.heldItemKeys(leftHand, leftHand == (entity.getMainArm() == HumanoidArm.LEFT)),
                Minecraft.getInstance().player)) {
                return;
            }
            int part = leftHand ? BodyAttachments.LEFT_ITEM : BodyAttachments.RIGHT_ITEM;
            edits = LayerEdits.resolve(entity, part, firstPerson);
            if (edits == LayerEdits.HIDDEN) return;
            drawn = LayerTints.tinted(source, part, buffers);
            if (drawn == null) return;
        }
        boolean scaled = apoli$scalable(entity, stack, context);
        if (!scaled && edits == LayerEdits.NONE) {
            original.call(entity, stack, context, leftHand, poseStack, drawn, level, light, overlay, seed);
            return;
        }
        poseStack.pushPose();
        if (edits == LayerEdits.EDITED) LayerEdits.apply(poseStack);
        if (scaled) {
            float scale = Scales.applied(entity, apoli$handScale(entity, stack, leftHand),
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            if (scale != 1.0F) poseStack.scale(scale, scale, scale);
        }
        original.call(entity, stack, context, leftHand, poseStack, drawn, level, light, overlay, seed);
        poseStack.popPose();
    }
}
