package dev.overgrown.apoli.util;

import net.minecraft.world.level.biome.Biome;

public final class BiomeClimate {
    private BiomeClimate() {}

    public static float humidity(Biome biome) {
        return biome.getModifiedClimateSettings().downfall();
    }
}
