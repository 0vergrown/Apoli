package dev.overgrown.apoli.util;

import dev.overgrown.apoli.access.BiomeHumidity;
import net.minecraft.world.level.biome.Biome;

public final class BiomeClimate {
    private BiomeClimate() {}

    public static float humidity(Biome biome) {
        return ((BiomeHumidity) (Object) biome).apoli$humidity();
    }
}
