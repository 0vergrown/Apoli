package dev.overgrown.apoli.mixin.biome;

import dev.overgrown.apoli.access.BiomeHumidity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Biome.class)
public abstract class BiomeHumidityMixin implements BiomeHumidity {
    @Unique
    private float apoli$humidity;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void apoli$keepHumidity(@Coerce Object climate, BiomeSpecialEffects effects,
                                    BiomeGenerationSettings generation, MobSpawnSettings spawns, CallbackInfo ci) {
        this.apoli$humidity = ((ClimateSettingsAccessor) climate).apoli$downfall();
    }

    @Override
    public float apoli$humidity() {
        return this.apoli$humidity;
    }
}
