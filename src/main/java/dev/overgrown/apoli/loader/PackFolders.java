package dev.overgrown.apoli.loader;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public final class PackFolders {
    private static final String[] FOLDERS = {
        "function", "recipe", "advancement", "loot_table", "predicate", "item_modifier", "structure",
        "tags/function", "tags/item", "tags/block", "tags/entity_type", "tags/fluid", "tags/game_event"
    };
    private static final String[] APOLI_FOLDERS = {"powers", "origins", "origin_layers", "global_powers", "skill_trees"};
    private static final String WORLD_PACK = "file/";

    private PackFolders() {}

    @FunctionalInterface
    public interface Lister {
        void list(String folder, PackResources.ResourceOutput output);
    }

    public static @Nullable String other(String path) {
        for (String folder : FOLDERS) {
            if (!path.startsWith(folder)) continue;
            int end = folder.length() + 1;
            if (path.length() < end || path.charAt(end - 1) != 's') continue;
            if (path.length() == end || path.charAt(end) == '/') return folder + path.substring(end);
        }
        return null;
    }

    public static boolean inEveryPack(String other) {
        return other.startsWith("recipe");
    }

    public static boolean readsBoth(PackResources pack) {
        if (pack.packId().startsWith(WORLD_PACK)) return true;
        boolean[] found = {false};
        for (String namespace : pack.getNamespaces(PackType.SERVER_DATA)) {
            for (String folder : APOLI_FOLDERS) {
                pack.listResources(PackType.SERVER_DATA, namespace, folder, (id, file) -> found[0] = true);
                if (found[0]) return true;
            }
        }
        return false;
    }

    public static void list(String folder, String other, PackResources.ResourceOutput output, Lister pack) {
        Set<ResourceLocation> seen = new HashSet<>();
        pack.list(folder, (id, file) -> {
            seen.add(id);
            output.accept(id, file);
        });
        pack.list(other, (id, file) -> {
            ResourceLocation renamed = id.withPath(folder + id.getPath().substring(other.length()));
            if (seen.add(renamed)) output.accept(renamed, file);
        });
    }
}
