package dev.overgrown.apoli.power;

import dev.overgrown.apoli.power.builtin.MultiplePower;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ApoliPowers {
    private static volatile Map<ResourceLocation, Power> POWERS = Map.of();
    private static volatile Map<ResourceLocation, ResourceLocation> PARENTS = Map.of();
    private static volatile Set<ResourceLocation> TYPES_IN_USE = Set.of();
    private static volatile Map<String, List<ResourceLocation>> BY_TAG = Map.of();

    private static volatile int GENERATION = 0;

    private ApoliPowers() {}

    public static int generation() {
        return GENERATION;
    }

    public static @Nullable Power get(ResourceLocation id) {
        return POWERS.get(id);
    }

    public static Map<ResourceLocation, Power> view() {
        return Collections.unmodifiableMap(POWERS);
    }

    public static boolean isSubPower(ResourceLocation id) {
        return PARENTS.containsKey(id);
    }

    public static @Nullable ResourceLocation parentOf(ResourceLocation id) {
        return PARENTS.get(id);
    }

    public static Set<ResourceLocation> grantableIds() {
        Set<ResourceLocation> out = new HashSet<>(POWERS.keySet());
        out.removeAll(PARENTS.keySet());
        return out;
    }

    public static List<ResourceLocation> withTag(String tag) {
        List<ResourceLocation> hit = BY_TAG.get(tag);
        return hit == null ? List.of() : hit;
    }

    public static boolean anyTagged() {
        return !BY_TAG.isEmpty();
    }

    public static boolean hasAnyTag(ResourceLocation id, List<String> tags) {
        Power power = POWERS.get(id);
        if (power == null || power.tags().isEmpty()) return false;
        for (int i = 0; i < tags.size(); i++) {
            if (power.hasTag(tags.get(i))) return true;
        }
        return false;
    }

    public static boolean anyOfType(ResourceLocation canonicalTypeId) {
        return TYPES_IN_USE.contains(canonicalTypeId);
    }

    public static void replaceAll(Map<ResourceLocation, Power> loaded) {
        POWERS = Map.copyOf(loaded);
        Map<ResourceLocation, ResourceLocation> parents = new HashMap<>();
        Set<ResourceLocation> types = new HashSet<>();
        Map<String, List<ResourceLocation>> byTag = new HashMap<>();
        for (Map.Entry<ResourceLocation, Power> entry : POWERS.entrySet()) {
            Power p = entry.getValue();
            if (p.config() instanceof MultiplePower.Cfg cfg) {
                for (ResourceLocation sub : cfg.subPowerIds()) parents.merge(sub, entry.getKey(), (a, b) -> a.compareTo(b) <= 0 ? a : b);
            }
            types.add(PowerTypeRegistry.resolveId(p.typeId()));
            for (String tag : p.tags()) {
                byTag.computeIfAbsent(tag, k -> new ArrayList<>()).add(entry.getKey());
            }
        }
        byTag.replaceAll((tag, ids) -> List.copyOf(ids));
        PARENTS = Map.copyOf(parents);
        TYPES_IN_USE = Set.copyOf(types);
        BY_TAG = Map.copyOf(byTag);
        GENERATION++;
    }
}
