package dev.overgrown.apoli.client.summon;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.client.render.ScaleRender;
import dev.overgrown.apoli.entity.summon.CloneEntity;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class CloneRenderer extends HumanoidMobRenderer<CloneEntity, CloneModel> {
    private static final float SITTING_DROP = 0.55F;

    private final CloneModel wideModel;
    private final CloneModel slimModel;

    public CloneRenderer(EntityRendererProvider.Context context) {
        super(context, new CloneModel(context.bakeLayer(SummonModelLayers.CLONE), false), 0.5f);
        this.wideModel = this.getModel();
        this.slimModel = new CloneModel(context.bakeLayer(SummonModelLayers.CLONE_SLIM), true);
        this.addLayer(new CloneArmorLayer(this, context));
        this.addLayer(new CloneCapeLayer(this));
        this.addLayer(new CloneTextureOverlayLayer(this));
    }

    @Override
    public void render(CloneEntity clone, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        this.model = resolveSlim(clone) ? this.slimModel : this.wideModel;
        if (clone.isSitting() && !clone.isPassenger()) {
            pose.pushPose();
            pose.translate(0.0F, -SITTING_DROP * clone.getScale() * ScaleRender.modelHeight(clone, partialTick), 0.0F);
            super.render(clone, yaw, partialTick, pose, buffers, light);
            pose.popPose();
        } else {
            super.render(clone, yaw, partialTick, pose, buffers, light);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CloneEntity clone) {
        net.minecraft.client.multiplayer.PlayerInfo disguise = ClientDisguiseManager.playerInfo(clone.getId());
        if (disguise != null) return disguise.getSkinLocation();
        boolean slim = resolveSlim(clone);
        ResourceLocation custom = clone.getCustomTexture(slim);
        if (custom != null) return custom;
        LivingEntity owner = clone.getOwner();
        if (owner != null) {
            CustomModelRenderPower.Config overlay = CustomModelRenderPower.firstReplace(owner);
            if (overlay != null) {
                return dev.overgrown.apoli.client.render.DynamicTextures.resolve(
                    slim ? overlay.slim() : overlay.wide(), owner);
            }
        }
        if (owner instanceof AbstractClientPlayer player) return player.getSkinTextureLocation();
        return DefaultPlayerSkin.getDefaultSkin();
    }

    @Override
    protected void scale(CloneEntity clone, PoseStack pose, float partialTick) {
        pose.scale(0.9375f, 0.9375f, 0.9375f);
    }

    public static boolean resolveSlim(CloneEntity clone) {
        net.minecraft.client.multiplayer.PlayerInfo disguise = ClientDisguiseManager.playerInfo(clone.getId());
        if (disguise != null) return "slim".equals(disguise.getModelName());
        if (clone.getCustomTexture(false) != null) return clone.isSlim();
        if (clone.getOwner() instanceof AbstractClientPlayer player) {
            return "slim".equals(player.getModelName());
        }
        return clone.isSlim();
    }
}
