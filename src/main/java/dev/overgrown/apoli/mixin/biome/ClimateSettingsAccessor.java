package dev.overgrown.apoli.mixin.biome;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.biome.Biome$ClimateSettings")
public interface ClimateSettingsAccessor {
    @Accessor("downfall")
    float apoli$downfall();
}
