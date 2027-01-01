package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.client.render.FeatureRenderers;
import dev.overgrown.apoli.client.render.LayerEdits;
import dev.overgrown.apoli.client.render.LayerTints;
import dev.overgrown.apoli.data.BodyAttachments;
import dev.overgrown.apoli.power.builtin.InvisibilityPower;
import dev.overgrown.apoli.power.builtin.PreventFeatureRenderPower;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
@OnlyIn(Dist.CLIENT)
public abstract class LivingEntityRendererPreventFeatureMixin {

    @WrapWithCondition(
        method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE",
                 target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/Entity;FFFFFF)V"))
    private boolean apoli$renderFeature(RenderLayer<?, ?> layer, PoseStack pose, MultiBufferSource buffers,
                                        int packedLight, Entity rendered, float limbSwing, float limbSwingAmount,
                                        float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        Entity source = rendered instanceof LivingEntity living
            ? ClientDisguiseManager.powerSource(living)
            : rendered;
        Player viewer = Minecraft.getInstance().player;
        FeatureRenderers.Feature feature = FeatureRenderers.of(layer.getClass());
        if (InvisibilityPower.inUse()) {
            int kind = feature.kind();
            if (kind != FeatureRenderers.OWN
                && (kind == FeatureRenderers.HELD ? InvisibilityPower.hidesHeldItems(source) : InvisibilityPower.hidesArmor(source))
                && rendered.isInvisibleTo(viewer)) {
                return false;
            }
        }
        if (PreventFeatureRenderPower.prevents(source, feature.keys(), viewer)) return false;
        if (feature.parts() == 0 || !(rendered instanceof LivingEntity wearer)) return true;

        int part = feature.parts() != BodyAttachments.ITEMS ? feature.parts()
            : wearer.getMainArm() == HumanoidArm.LEFT ? BodyAttachments.LEFT_ITEM : BodyAttachments.RIGHT_ITEM;
        int edits = LayerEdits.resolve(wearer, part, false);
        if (edits == LayerEdits.HIDDEN) return false;
        MultiBufferSource drawn = LayerTints.tinted(source, part, buffers);
        if (drawn == null) return false;
        if (edits == LayerEdits.NONE && drawn == buffers) return true;

        if (edits == LayerEdits.EDITED) {
            pose.pushPose();
            LayerEdits.applyWorn(pose, layer.getParentModel(), part);
        }
        @SuppressWarnings("unchecked")
        RenderLayer<LivingEntity, ?> worn = (RenderLayer<LivingEntity, ?>) layer;
        worn.render(pose, drawn, packedLight, wearer, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
        if (edits == LayerEdits.EDITED) pose.popPose();
        return false;
    }
}
