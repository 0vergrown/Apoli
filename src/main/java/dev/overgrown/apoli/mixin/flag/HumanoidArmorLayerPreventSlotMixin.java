package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.client.render.FeatureRenderers;
import dev.overgrown.apoli.client.render.LayerEdits;
import dev.overgrown.apoli.client.render.LayerTints;
import dev.overgrown.apoli.power.builtin.PreventFeatureRenderPower;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HumanoidArmorLayer.class)
@OnlyIn(Dist.CLIENT)
public abstract class HumanoidArmorLayerPreventSlotMixin<T extends LivingEntity, M extends HumanoidModel<T>, A extends HumanoidModel<T>>
    extends RenderLayer<T, M> {

    protected HumanoidArmorLayerPreventSlotMixin(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Shadow
    protected abstract void renderArmorPiece(PoseStack pose, MultiBufferSource buffers, T entity, EquipmentSlot slot,
                                             int light, A model, float limbSwing, float limbSwingAmount,
                                             float partialTick, float ageInTicks, float netHeadYaw, float headPitch);

    @SuppressWarnings("unchecked")
    @WrapWithCondition(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
        at = @At(value = "INVOKE",
                 target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V"))
    private boolean apoli$renderArmorSlot(HumanoidArmorLayer<?, ?, ?> layer, PoseStack pose, MultiBufferSource buffers,
                                          LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<?> model,
                                          float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                                          float netHeadYaw, float headPitch) {
        String[] keys = FeatureRenderers.armorSlotKeys(slot);
        if (keys == null) return true;
        Entity source = ClientDisguiseManager.powerSource(entity);
        if (PreventFeatureRenderPower.prevents(source, keys, Minecraft.getInstance().player)) return false;

        int part = FeatureRenderers.armorSlotPart(slot);
        int edits = LayerEdits.resolve(entity, part, false);
        if (edits == LayerEdits.HIDDEN) return false;
        MultiBufferSource drawn = LayerTints.tinted(source, part, buffers);
        if (drawn == null) return false;
        if (edits == LayerEdits.NONE && drawn == buffers) return true;

        if (edits == LayerEdits.EDITED) {
            pose.pushPose();
            LayerEdits.applyWorn(pose, this.getParentModel(), part);
        }
        this.renderArmorPiece(pose, drawn, (T) entity, slot, light, (A) model, limbSwing, limbSwingAmount, partialTick,
            ageInTicks, netHeadYaw, headPitch);
        if (edits == LayerEdits.EDITED) pose.popPose();
        return false;
    }
}
