package dev.overgrown.apoli.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.overgrown.apoli.client.render.model.ExtraModelParts;
import dev.overgrown.apoli.compat.entitymodelfeatures.EntityModelFeaturesCompat;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower.ResolvedLayer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class TextureOverlays {
    private TextureOverlays() {}

    private static final ThreadLocal<List<ModelPart>> PARTS = ThreadLocal.withInitial(() -> new ArrayList<>(8));

    public static void render(EntityModel<?> model, ResolvedLayer layer, ResourceLocation texture, float alphaScale,
                              float ageInTicks, @Nullable Entity subject, PoseStack pose, MultiBufferSource buffers,
                              int light) {
        float alpha = layer.alpha() * alphaScale;
        ResourceLocation bound = ShaderAlpha.texture(texture, layer.mode(), alpha);
        if (bound != texture) alpha = 1.0F;
        int color = FastColor.ARGB32.colorFromFloat(alpha, layer.red(), layer.green(), layer.blue());
        VertexConsumer consumer = buffers.getBuffer(
            OverlayRenderTypes.forMode(layer.mode(), bound, ageInTicks, layer.scrollSpeed()));
        PartInflation inflation = layer.scale() == 1.0F ? null : PartInflation.get();
        List<ModelPart> parts = layer.wholeModel() ? null : partsOf(model, layer.bodyParts(), subject);
        ModelPartNames.Named named = parts != null && !(model instanceof HumanoidModel<?>) && !(model instanceof ExtraModelParts)
            ? ModelPartNames.named(model) : null;
        EntityModelFeaturesCompat.holdPose();
        try {
            if (parts == null) {
                boolean whole = inflation != null && !inflation.inflate(model, layer.scale());
                if (whole) {
                    pose.pushPose();
                    pose.scale(layer.scale(), layer.scale(), layer.scale());
                }
                model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY, color);
                if (whole) pose.popPose();
            } else {
                for (int i = 0; i < parts.size(); i++) {
                    ModelPart part = parts.get(i);
                    if (parts.indexOf(part) != i) continue;
                    ModelPart[] chain = named == null ? null : named.chain(part);
                    boolean chained = chain != null && chain.length > 0;
                    if (chained) {
                        pose.pushPose();
                        for (int c = 0; c < chain.length; c++) chain[c].translateAndRotate(pose);
                    }
                    if (inflation != null) inflation.inflate(part, layer.scale());
                    part.render(pose, consumer, light, OverlayTexture.NO_OVERLAY, color);
                    if (inflation != null) inflation.restore();
                    if (chained) pose.popPose();
                }
                parts.clear();
            }
        } finally {
            if (inflation != null) inflation.restore();
            EntityModelFeaturesCompat.releasePose();
        }
    }

    @Nullable
    private static List<ModelPart> partsOf(EntityModel<?> model, List<BodyPart> bodyParts, @Nullable Entity subject) {
        List<ModelPart> parts = PARTS.get();
        parts.clear();
        if (model instanceof HumanoidModel<?> humanoid) {
            for (int i = 0; i < bodyParts.size(); i++) {
                ModelPartLookup.resolveInto(humanoid, bodyParts.get(i).sided(subject), parts);
            }
            return parts;
        }
        if (model instanceof ExtraModelParts extra) {
            for (int i = 0; i < bodyParts.size(); i++) {
                extra.collectExtraParts(bodyParts.get(i).key(), parts);
            }
            return parts;
        }
        java.util.Map<String, ModelPart> named = ModelPartNames.of(model);
        if (named.isEmpty()) return null;
        for (int i = 0; i < bodyParts.size(); i++) {
            BodyPart part = bodyParts.get(i);
            if (part.isEverything()) return null;
            ModelPart found = named.get(part.key());
            if (found != null) parts.add(found);
        }
        return parts;
    }

    public static void renderArm(ResolvedLayer layer, ResourceLocation texture, float alphaScale, float ageInTicks,
                                 ModelPart arm, ModelPart sleeve, PoseStack pose, MultiBufferSource buffers, int light) {
        float alpha = layer.alpha() * alphaScale;
        ResourceLocation bound = ShaderAlpha.texture(texture, layer.mode(), alpha);
        if (bound != texture) alpha = 1.0F;
        int color = FastColor.ARGB32.colorFromFloat(alpha, layer.red(), layer.green(), layer.blue());
        VertexConsumer consumer = buffers.getBuffer(
            OverlayRenderTypes.forMode(layer.mode(), bound, ageInTicks, layer.scrollSpeed()));
        PartInflation inflation = layer.scale() == 1.0F ? null : PartInflation.get();
        EntityModelFeaturesCompat.holdPose();
        try {
            if (inflation != null) {
                inflation.inflate(arm, layer.scale());
                inflation.inflate(sleeve, layer.scale());
            }
            arm.render(pose, consumer, light, OverlayTexture.NO_OVERLAY, color);
            sleeve.render(pose, consumer, light, OverlayTexture.NO_OVERLAY, color);
        } finally {
            if (inflation != null) inflation.restore();
            EntityModelFeaturesCompat.releasePose();
        }
    }

    public static boolean affectsArm(HumanoidModel<?> model, ResolvedLayer layer, @Nullable Entity subject,
                                     ModelPart arm, ModelPart sleeve) {
        if (layer.wholeModel()) return true;
        List<BodyPart> bodyParts = layer.bodyParts();
        for (int i = 0; i < bodyParts.size(); i++) {
            BodyPart part = bodyParts.get(i).sided(subject);
            if (ModelPartLookup.affects(model, part, arm) || ModelPartLookup.affects(model, part, sleeve)) return true;
        }
        return false;
    }
}
