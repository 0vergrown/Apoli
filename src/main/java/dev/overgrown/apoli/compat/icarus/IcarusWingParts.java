package dev.overgrown.apoli.compat.icarus;

import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.client.render.AttachmentParts;
import dev.overgrown.apoli.client.render.HandRenderPass;
import dev.overgrown.apoli.client.render.ModelColorState;
import dev.overgrown.apoli.client.render.ModelPartAnimator;
import dev.overgrown.apoli.client.render.ModelPartEdits;
import dev.overgrown.apoli.data.BodyAttachments;
import dev.overgrown.apoli.data.ModelPartTimeline;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class IcarusWingParts {
    private static final float[] COLOURS = AttachmentParts.newColours();
    private static final int RIGHT = BodyAttachments.index(BodyAttachments.RIGHT_WING) * AttachmentParts.STRIDE;
    private static final int LEFT = BodyAttachments.index(BodyAttachments.LEFT_WING) * AttachmentParts.STRIDE;

    private float[] rightOriginal;
    private float[] leftOriginal;
    private boolean edited;

    public void restore(ModelPart rightWing, ModelPart leftWing) {
        if (!edited) return;
        ModelPartEdits.restore(rightWing, rightOriginal);
        ModelPartEdits.restore(leftWing, leftOriginal);
        edited = false;
    }

    public void edit(LivingEntity entity, ModelPart rightWing, ModelPart leftWing) {
        if (rightOriginal == null) {
            rightOriginal = ModelPartEdits.snapshot(rightWing);
            leftOriginal = ModelPartEdits.snapshot(leftWing);
        }
        if (apply(entity, rightWing, leftWing, rightOriginal, leftOriginal)) {
            edited = true;
        }
    }

    private static boolean apply(LivingEntity entity, ModelPart rightWing, ModelPart leftWing,
                                 float[] rightOriginal, float[] leftOriginal) {
        boolean edited = false;
        List<ModelPartTimeline.Slot> slots = ModelPartAnimator.update(entity);
        if (!slots.isEmpty()) {
            boolean handPass = HandRenderPass.active();
            for (int i = 0; i < slots.size(); i++) {
                ModelPartTimeline.Slot slot = slots.get(i);
                if (slot.weight() <= 0.0F || !slot.rendersIn(handPass)) continue;
                int bits = slot.transformation().bodyPart().attachments();
                if ((bits & BodyAttachments.RIGHT_WING) != 0) {
                    ModelPartEdits.apply(rightWing, slot, rightOriginal, 0);
                    edited = true;
                }
                if ((bits & BodyAttachments.LEFT_WING) != 0) {
                    ModelPartEdits.apply(leftWing, slot, leftOriginal, 0);
                    edited = true;
                }
            }
        }
        if (AttachmentParts.colours(ClientDisguiseManager.powerSource(entity), COLOURS)) {
            if (AttachmentParts.tinted(COLOURS, RIGHT)) ModelColorState.attach(rightWing, COLOURS, RIGHT);
            if (AttachmentParts.tinted(COLOURS, LEFT)) ModelColorState.attach(leftWing, COLOURS, LEFT);
        }
        return edited;
    }
}
