package dev.overgrown.apoli.compat.exposure.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("sectionOcclusionGraph")
    SectionOcclusionGraph apoli$occlusionGraph();

    @Accessor("visibleSections")
    ObjectArrayList<Object> apoli$visible();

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
