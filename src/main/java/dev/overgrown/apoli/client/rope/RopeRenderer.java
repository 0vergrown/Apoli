package dev.overgrown.apoli.client.rope;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.overgrown.apoli.client.particle.RenderedPoses;
import dev.overgrown.apoli.data.ModelPartAnchor;
import dev.overgrown.apoli.rope.RopeAnchor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class RopeRenderer {
    private RopeRenderer() {}

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        if (RopeClientManager.getAll().isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        PoseStack poseStack = event.getPoseStack();
        Camera camera = event.getCamera();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float tickDelta = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        boolean drewAny = false;
        for (VerletRopeState rope : RopeClientManager.getAll()) {
            if (!rope.visible || rope.points.size() < 2) continue;
            drawRope(poseStack, buffers, camera, level, tickDelta, rope);
            drewAny = true;
        }
        if (drewAny) buffers.endBatch();
    }

    private static void drawRope(PoseStack poseStack, MultiBufferSource consumers, Camera camera,
                                 ClientLevel level, float tickDelta, VerletRopeState rope) {
        Vec3 cameraPos = camera.getPosition();
        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);

        VertexConsumer vc = consumers.getBuffer(RenderType.text(rope.look.texture()));

        int last = rope.points.size() - 1;
        Vec3 fromShift = shift(rope.from, rope.points.get(0), level, tickDelta);
        Vec3 toShift = shift(rope.to, rope.points.get(last), level, tickDelta);
        float halfWidth = rope.look.width() * 0.5f;

        for (int i = 0; i < last; i++) {
            Vec3 a = pointAt(rope, i, last, fromShift, toShift, tickDelta);
            Vec3 b = pointAt(rope, i + 1, last, fromShift, toShift, tickDelta);
            int light = rope.look.emissive() ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(level, BlockPos.containing(a.add(b).scale(0.5)));

            Vec3 dir = b.subtract(a);
            if (dir.lengthSqr() < 1e-6) continue;
            dir = dir.normalize();
            Vec3 view = cameraPos.subtract(a).normalize();
            Vec3 right = dir.cross(view);
            if (right.lengthSqr() < 1e-6) continue;
            right = right.normalize().scale(halfWidth);

            Vec3 a1 = a.add(right);
            Vec3 a2 = a.subtract(right);
            Vec3 b1 = b.add(right);
            Vec3 b2 = b.subtract(right);

            vertex(poseStack, vc, a1, 0f, 0f, light);
            vertex(poseStack, vc, b1, 0f, 1f, light);
            vertex(poseStack, vc, b2, 1f, 1f, light);
            vertex(poseStack, vc, a2, 1f, 0f, light);
        }

        poseStack.popPose();
    }

    private static Vec3 pointAt(VerletRopeState rope, int index, int last, Vec3 fromShift, Vec3 toShift, float tickDelta) {
        RopePoint point = rope.points.get(index);
        Vec3 at = point.prevPos.lerp(point.pos, tickDelta);
        if (fromShift == Vec3.ZERO && toShift == Vec3.ZERO) return at;
        return at.add(fromShift.lerp(toShift, index / (double) last));
    }

    private static Vec3 shift(RopeAnchor anchor, RopePoint end, Level level, float tickDelta) {
        if (!(anchor instanceof RopeAnchor.OfEntity attached) || attached.part() == null) return Vec3.ZERO;
        Entity entity = attached.entity(level);
        if (entity == null) return Vec3.ZERO;
        Vec3 base = entity.getPosition(tickDelta);
        ModelPartAnchor.Frame frame = RenderedPoses.frameOf(entity, attached.part(), base, tickDelta);
        return frame == null ? Vec3.ZERO : base.add(frame.pivot()).subtract(end.prevPos.lerp(end.pos, tickDelta));
    }

    private static void vertex(PoseStack poseStack, VertexConsumer vc, Vec3 pos, float u, float v, int light) {
        PoseStack.Pose entry = poseStack.last();
        vc.addVertex(entry.pose(), (float) pos.x, (float) pos.y, (float) pos.z)
            .setColor(255, 255, 255, 255)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(0, 1, 0);
    }
}
