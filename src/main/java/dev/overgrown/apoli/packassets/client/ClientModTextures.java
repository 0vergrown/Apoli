package dev.overgrown.apoli.packassets.client;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

@Environment(EnvType.CLIENT)
public final class ClientModTextures {
    private ClientModTextures() {}

    public static final String PACK_NAME = "apoli_mod_data_textures";
    private static final PackLocationInfo LOCATION = new PackLocationInfo(PACK_NAME,
        Component.literal("Mod data pack textures"), PackSource.BUILT_IN, Optional.empty());
    private static final Pack.Metadata METADATA = new Pack.Metadata(
        Component.literal("Data pack textures inside installed mods (Apoli)"),
        PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());

    private static volatile Map<ResourceLocation, Path> files;

    @Nullable
    public static Pack profile() {
        Map<ResourceLocation, Path> found = index();
        if (found.isEmpty()) return null;
        return new Pack(LOCATION, new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return new AssetPackResources(location, found);
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return new AssetPackResources(location, found);
            }
        }, METADATA, new PackSelectionConfig(true, Pack.Position.BOTTOM, true));
    }

    private static Map<ResourceLocation, Path> index() {
        Map<ResourceLocation, Path> local = files;
        if (local != null) return local;
        synchronized (ClientModTextures.class) {
            if (files == null) files = scan();
            return files;
        }
    }

    private static Map<ResourceLocation, Path> scan() {
        Map<ResourceLocation, Path> found = new HashMap<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            for (Path root : mod.getRootPaths()) {
                try {
                    collect(root.resolve("data"), found);
                } catch (IOException | RuntimeException e) {
                    Apoli.LOGGER.warn("[Apoli] Could not read the data pack textures of mod {}: {}",
                        mod.getMetadata().getId(), e.toString());
                }
            }
        }
        if (!found.isEmpty()) {
            Apoli.LOGGER.info("[Apoli] {} data pack texture file(s) come from installed mods; they load with the mods and are never downloaded.",
                found.size());
        }
        return Collections.unmodifiableMap(found);
    }

    static void collect(Path data, Map<ResourceLocation, Path> out) throws IOException {
        if (!Files.isDirectory(data)) return;
        try (DirectoryStream<Path> namespaces = Files.newDirectoryStream(data)) {
            for (Path folder : namespaces) {
                String namespace = name(folder);
                if (!ResourceLocation.isValidNamespace(namespace)) continue;
                Path textures = folder.resolve("textures");
                if (!Files.isDirectory(textures)) continue;
                try (Stream<Path> walk = Files.walk(textures)) {
                    Iterator<Path> it = walk.iterator();
                    while (it.hasNext()) {
                        Path file = it.next();
                        String path = folder.relativize(file).toString().replace('\\', '/');
                        if (!path.endsWith(".png") && !path.endsWith(".png.mcmeta")) continue;
                        if (!Files.isRegularFile(file)) continue;
                        ResourceLocation id = ResourceLocation.tryBuild(namespace, path);
                        if (id != null) out.putIfAbsent(id, file);
                    }
                }
            }
        }
    }

    private static String name(Path folder) {
        Path last = folder.getFileName();
        String name = last == null ? "" : last.toString();
        return name.endsWith("/") ? name.substring(0, name.length() - 1) : name;
    }
}
