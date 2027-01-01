package dev.overgrown.apoli.mixin.modelparts;

import dev.overgrown.apoli.client.render.HandRenderPass;
import dev.overgrown.apoli.client.render.ModelPartAnimator;
import dev.overgrown.apoli.client.render.ModelPartEdits;
import dev.overgrown.apoli.client.render.ModelPartLookup;
import dev.overgrown.apoli.data.BodyPart;
import dev.overgrown.apoli.data.ModelPartTimeline;
import dev.overgrown.apoli.data.PoseMath;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(PlayerModel.class)
@OnlyIn(Dist.CLIENT)
public abstract class PlayerModelSkinLayersMixin {

    @Unique
    private final List<ModelPart> apoli$skinLayers = new ArrayList<>(2);

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void apoli$editSkinLayers(LivingEntity entity, float limbSwing, float limbSwingAmount, float age, float yaw,
                                      float pitch, CallbackInfo ci) {
        List<ModelPartTimeline.Slot> slots = ModelPartAnimator.update(entity);
        for (int i = 0; i < slots.size(); i++) {
            ModelPartTimeline.Slot slot = slots.get(i);
            BodyPart part = slot.transformation().bodyPart(entity);
            if (!part.isSkinLayer() || slot.weight() <= 0.0F || !PoseMath.isSpatial(slot.transformation().type())
                || !slot.rendersIn(HandRenderPass.active())) {
                continue;
            }
            ModelPartLookup.ownPartsInto((PlayerModel<?>) (Object) this, part, apoli$skinLayers);
            for (int p = 0; p < apoli$skinLayers.size(); p++) ModelPartEdits.apply(apoli$skinLayers.get(p), slot, null, 0);
            apoli$skinLayers.clear();
        }
    }
}
