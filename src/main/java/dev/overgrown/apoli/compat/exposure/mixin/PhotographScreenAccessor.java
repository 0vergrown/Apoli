package dev.overgrown.apoli.compat.exposure.mixin;

import io.github.mortuusars.exposure.client.gui.component.SteppedZoom;
import io.github.mortuusars.exposure.client.gui.screen.PhotographScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PhotographScreen.class, remap = false)
public interface PhotographScreenAccessor {
    @Accessor("x")
    float apoli$x();

    @Accessor("y")
    float apoli$y();

    @Accessor("zoom")
    SteppedZoom apoli$zoom();
}
