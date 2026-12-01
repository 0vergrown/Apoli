package dev.overgrown.apoli.compat.exposure.mixin;

import io.github.mortuusars.exposure.client.ExposureStore;
import io.github.mortuusars.exposure.world.level.storage.RequestedPalettedExposure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(value = ExposureStore.class, remap = false)
public interface ExposureStoreAccessor {
    @Accessor("exposures")
    Map<String, RequestedPalettedExposure> apoli$exposures();
}
