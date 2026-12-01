package dev.overgrown.apoli.compat.exposure.client;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.compat.exposure.mixin.LevelRendererAccessor;
import dev.overgrown.apoli.compat.exposure.mixin.SectionOcclusionGraphAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

// Draws a picture's view without changing the player's own. Which chunks can be seen is worked out for one camera at a
// time, so the player's would flicker, and sounds would be heard from the picture until the next frame.
public final class PictureDraw {
    private @Nullable Object pictureGraph;
    private @Nullable Saved saved;

    private record Saved(@Nullable Object graph, List<Object> visible, double x, double y, double z, double rotX, double rotY,
                         Vec3 cameraPos, float cameraYaw, float cameraPitch, boolean detached) {}

    public void begin() {
        Minecraft minecraft = Minecraft.getInstance();
        LevelRendererAccessor renderer = (LevelRendererAccessor) minecraft.levelRenderer;
        SectionOcclusionGraphAccessor graph = (SectionOcclusionGraphAccessor) renderer.apoli$occlusionGraph();
        waitFor(graph.apoli$update());
        Camera camera = minecraft.gameRenderer.getMainCamera();
        saved = new Saved(graph.apoli$graph().get(), new ArrayList<>(renderer.apoli$visible()), renderer.apoli$prevCamX(),
            renderer.apoli$prevCamY(), renderer.apoli$prevCamZ(), renderer.apoli$prevCamRotX(), renderer.apoli$prevCamRotY(),
            camera.getPosition(), camera.getYRot(), camera.getXRot(), camera.isDetached());
        if (pictureGraph != null) graph.apoli$graph().set(pictureGraph);
        graph.apoli$needsUpdate(true);
        graph.apoli$needsFrustumUpdate().set(true);
    }

    public void end() {
        if (saved == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        LevelRendererAccessor renderer = (LevelRendererAccessor) minecraft.levelRenderer;
        SectionOcclusionGraphAccessor graph = (SectionOcclusionGraphAccessor) renderer.apoli$occlusionGraph();
        waitFor(graph.apoli$update());
        pictureGraph = graph.apoli$graph().get();
        graph.apoli$graph().set(saved.graph());
        graph.apoli$needsUpdate(true);
        graph.apoli$needsFrustumUpdate().set(true);
        renderer.apoli$visible().clear();
        renderer.apoli$visible().addAll(saved.visible());
        renderer.apoli$prevCamX(saved.x());
        renderer.apoli$prevCamY(saved.y());
        renderer.apoli$prevCamZ(saved.z());
        renderer.apoli$prevCamRotX(saved.rotX());
        renderer.apoli$prevCamRotY(saved.rotY());
        ((PictureCamera) minecraft.gameRenderer.getMainCamera()).apoli$place(saved.cameraPos(), saved.cameraYaw(),
            saved.cameraPitch(), saved.detached());
        saved = null;
    }

    private static void waitFor(@Nullable Future<?> update) {
        if (update == null) return;
        try {
            update.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException e) {
            Apoli.LOGGER.error("[Apoli] Could not update the visible chunks", e);
        }
    }
}
