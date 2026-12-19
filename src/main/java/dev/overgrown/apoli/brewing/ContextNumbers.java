package dev.overgrown.apoli.brewing;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class ContextNumbers {
    private ContextNumbers() {}

    public static final ResourceLocation BREWING_USES_DEFAULT = ResourceLocation.withDefaultNamespace("brewing/uses_default");
    public static final ResourceLocation BREWING_SPEED_DEFAULT = ResourceLocation.withDefaultNamespace("brewing/speed_default");

    private static final Map<ResourceLocation, Integer> BUILT_IN_INTS = Map.of(BREWING_USES_DEFAULT, 20);
    private static final Map<ResourceLocation, Float> BUILT_IN_FLOATS = Map.of(BREWING_SPEED_DEFAULT, 1.0F);

    private static volatile Map<ResourceLocation, Integer> ints = BUILT_IN_INTS;
    private static volatile Map<ResourceLocation, Float> floats = BUILT_IN_FLOATS;

    public static int intValue(ResourceLocation key, int fallback) {
        Integer value = ints.get(key);
        return value != null ? value : fallback;
    }

    public static float floatValue(ResourceLocation key, float fallback) {
        Float value = floats.get(key);
        return value != null ? value : fallback;
    }

    static void install(Map<ResourceLocation, Integer> loadedInts, Map<ResourceLocation, Float> loadedFloats) {
        Map<ResourceLocation, Integer> nextInts = new HashMap<>(BUILT_IN_INTS);
        nextInts.putAll(loadedInts);
        Map<ResourceLocation, Float> nextFloats = new HashMap<>(BUILT_IN_FLOATS);
        nextFloats.putAll(loadedFloats);
        ints = Map.copyOf(nextInts);
        floats = Map.copyOf(nextFloats);
    }
}
