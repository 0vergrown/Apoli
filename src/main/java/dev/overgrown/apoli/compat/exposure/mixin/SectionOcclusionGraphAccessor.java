package dev.overgrown.apoli.compat.exposure.mixin;

import net.minecraft.client.renderer.SectionOcclusionGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Mixin(SectionOcclusionGraph.class)
public interface SectionOcclusionGraphAccessor {
    @Accessor("currentGraph")
    AtomicReference<Object> apoli$graph();

    @Accessor("fullUpdateTask")
    Future<?> apoli$update();

    @Accessor("needsFrustumUpdate")
    AtomicBoolean apoli$needsFrustumUpdate();

    @Accessor("needsFullUpdate")
    void apoli$needsUpdate(boolean value);
}
