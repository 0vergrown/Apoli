package dev.overgrown.apoli.loader;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class RecipeFolder {
    public static final String DIRECTORY = "recipe";
    private static final String LEGACY = "recipes";
    private static final Logger LOG = LogUtils.getLogger();

    private RecipeFolder() {}

    public static void merge(ResourceManager manager, Map<ResourceLocation, JsonElement> recipes) {
        Map<ResourceLocation, JsonDataFiles.Source> sources = JsonDataFiles.topSources(manager, DIRECTORY, LOG);
        if (sources.isEmpty()) return;
        IdentityHashMap<PackResources, Integer> ranks = null;
        for (Map.Entry<ResourceLocation, JsonDataFiles.Source> entry : sources.entrySet()) {
            ResourceLocation id = entry.getKey();
            JsonDataFiles.Source source = entry.getValue();
            if (recipes.containsKey(id)) {
                if (ranks == null) ranks = ranks(manager);
                if (rank(ranks, source.resource()) < legacyRank(manager, ranks, id)) continue;
            }
            JsonElement json = JsonDataFiles.read(source, id, LOG);
            if (json != null) recipes.put(id, json);
        }
    }

    private static IdentityHashMap<PackResources, Integer> ranks(ResourceManager manager) {
        List<PackResources> packs = manager.listPacks().toList();
        IdentityHashMap<PackResources, Integer> ranks = new IdentityHashMap<>(packs.size());
        for (int i = 0; i < packs.size(); i++) ranks.put(packs.get(i), i);
        return ranks;
    }

    private static int legacyRank(ResourceManager manager, IdentityHashMap<PackResources, Integer> ranks, ResourceLocation id) {
        Optional<Resource> legacy = manager.getResource(id.withPath(LEGACY + "/" + id.getPath() + ".json"));
        return legacy.map(resource -> rank(ranks, resource)).orElse(-1);
    }

    private static int rank(IdentityHashMap<PackResources, Integer> ranks, Resource resource) {
        Integer rank = ranks.get(resource.source());
        return rank == null ? -1 : rank;
    }
}
