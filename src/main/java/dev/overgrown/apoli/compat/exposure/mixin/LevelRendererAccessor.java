package dev.overgrown.apoli.compat.exposure.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("renderChunkStorage")
    AtomicReference<Object> apoli$graph();

    @Accessor("lastFullRenderChunkUpdate")
    Future<?> apoli$update();

    @Accessor("renderChunksInFrustum")
    ObjectArrayList<Object> apoli$visible();

    @Accessor("needsFrustumUpdate")
    AtomicBoolean apoli$needsFrustumUpdate();

    @Accessor("needsFullRenderChunkUpdate")
    void apoli$needsUpdate(boolean value);

    @Accessor("prevCamX")
    double apoli$prevCamX();

    @Accessor("prevCamX")
    void apoli$prevCamX(double value);

    @Accessor("prevCamY")
    double apoli$prevCamY();

    @Accessor("prevCamY")
    void apoli$prevCamY(double value);

    @Accessor("prevCamZ")
    double apoli$prevCamZ();

    @Accessor("prevCamZ")
    void apoli$prevCamZ(double value);

    @Accessor("prevCamRotX")
    double apoli$prevCamRotX();

    @Accessor("prevCamRotX")
    void apoli$prevCamRotX(double value);

    @Accessor("prevCamRotY")
    double apoli$prevCamRotY();

    @Accessor("prevCamRotY")
    void apoli$prevCamRotY(double value);
}
