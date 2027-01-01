package dev.overgrown.apoli.packassets.client;

import dev.overgrown.apoli.compat.replay.ReplaySnapshot;
import dev.overgrown.apoli.compat.replay.Replays;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.packassets.AssetNetwork;
import dev.overgrown.apoli.packassets.PackAssets;
import dev.overgrown.apoli.packassets.PackTextures;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

@Environment(EnvType.CLIENT)
public final class ClientPackAssets {
    private ClientPackAssets() {}

    public static final String PACK_NAME = "apoli_data_pack_assets";
    private static final PackLocationInfo LOCATION = new PackLocationInfo(PACK_NAME,
        Component.literal("Data pack assets"), PackSource.SERVER, Optional.empty());
    private static final Pack.Metadata METADATA = new Pack.Metadata(Component.literal("Sent by the server (Apoli)"),
        PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());

    private static final class Incoming {
        final AssetNetwork.Listed listed;
        byte[] data;
        int received;

        Incoming(AssetNetwork.Listed listed) {
            this.listed = listed;
        }
    }

    private static int generation = -1;
    private static List<AssetNetwork.Listed> arriving = new ArrayList<>();
    private static List<AssetNetwork.Listed> pending = List.of();
    private static String pendingHash = "";
    private static final Map<String, Incoming> INCOMING = new HashMap<>();
    private static volatile Map<ResourceLocation, Path> active;
    private static String activeHash = "";
    private static boolean activeOverrides;
    private static boolean restored;
    private static String rejectedHash = "";
    private static int waitingForList = -1;
    private static int manifestToken;
    private static final int LIST_TIMEOUT_TICKS = 200;

    public static void init() {
        restore();
        ClientPlayNetworking.registerGlobalReceiver(AssetNetwork.Manifest.TYPE, (manifest, context) -> {
            onManifestPart(manifest);
            ReplaySnapshot.keep(manifest);
        });
        ClientPlayNetworking.registerGlobalReceiver(AssetNetwork.Chunk.TYPE, (chunk, context) -> onChunk(chunk));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            generation = -1;
            manifestToken++;
            arriving = new ArrayList<>();
            pending = List.of();
            INCOMING.clear();
            waitingForList = -1;
        }));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> waitingForList = Replays.active() ? -1 : 0);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (waitingForList >= 0 && ++waitingForList > LIST_TIMEOUT_TICKS) {
                waitingForList = -1;
                if (active != null && overridesOthers(active)) {
                    Apoli.LOGGER.info("[Apoli] This server sends no data pack assets; removing the pack from the previous server.");
                    apply(null, "", false, null);
                }
            }
        });
    }

    public static void onReloadFailed() {
        if (active == null) return;
        Apoli.LOGGER.error("[Apoli] Resources failed to reload with the server's data pack assets loaded; the pack was removed.");
        rejectedHash = activeHash;
        active = null;
        activeHash = "";
        activeOverrides = false;
        remember(null);
    }

    @Nullable
    public static Pack profile() {
        restore();
        Map<ResourceLocation, Path> files = active;
        if (files == null) return null;
        return new Pack(LOCATION, new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo location) {
                return new AssetPackResources(location, files);
            }

            @Override
            public PackResources openFull(PackLocationInfo location, Pack.Metadata metadata) {
                return new AssetPackResources(location, files);
            }
        }, METADATA, new PackSelectionConfig(true, Pack.Position.TOP, true));
    }

    private static Path cacheDir() {
        return FabricLoader.getInstance().getGameDir().resolve("apoli-asset-cache");
    }

    private static Path cacheFile(String hash) {
        return cacheDir().resolve(hash);
    }

    private static synchronized void restore() {
        if (restored) return;
        restored = true;
        try {
            Path state = cacheDir().resolve("active.txt");
            if (!Files.isRegularFile(state)) return;
            List<String> lines = Files.readAllLines(state);
            if (lines.size() < 3 || !PackTextures.hex40(lines.get(0))) return;
            Map<ResourceLocation, Path> files = new HashMap<>();
            for (String line : lines.subList(2, lines.size())) {
                int tab = line.indexOf('\t');
                if (tab < 0) return;
                String path = line.substring(0, tab);
                String hash = line.substring(tab + 1);
                if (!PackAssets.valid(path) || !PackTextures.hex40(hash) || !Files.isRegularFile(cacheFile(hash))) return;
                ResourceLocation id = id(path);
                if (id != null) files.put(id, cacheFile(hash));
            }
            active = files;
            activeHash = lines.get(0);
            activeOverrides = lines.get(1).equals("overrides");
        } catch (IOException | RuntimeException e) {
            Apoli.LOGGER.warn("[Apoli] Could not restore data pack assets: {}", e.toString());
        }
    }

    @Nullable
    private static ResourceLocation id(String path) {
        int slash = path.indexOf('/');
        return ResourceLocation.tryBuild(path.substring(0, slash), path.substring(slash + 1));
    }

    private static void remember(@Nullable List<AssetNetwork.Listed> files) {
        try {
            Path state = cacheDir().resolve("active.txt");
            if (files == null) {
                Files.deleteIfExists(state);
                return;
            }
            List<String> lines = new ArrayList<>(files.size() + 2);
            lines.add(activeHash);
            lines.add(activeOverrides ? "overrides" : "adds");
            for (AssetNetwork.Listed f : files) lines.add(f.path() + "\t" + f.hash());
            Files.createDirectories(state.getParent());
            Files.write(state, lines);
        } catch (IOException e) {
            Apoli.LOGGER.warn("[Apoli] Could not remember data pack assets: {}", e.toString());
        }
    }

    private static void onManifestPart(AssetNetwork.Manifest part) {
        if (part.first()) arriving = new ArrayList<>();
        if (arriving.size() + part.files().size() > PackAssets.MAX_COUNT) {
            Apoli.LOGGER.warn("[Apoli] The server's data pack asset list is too long; it was ignored.");
            arriving = new ArrayList<>();
            return;
        }
        arriving.addAll(part.files());
        if (part.last()) {
            List<AssetNetwork.Listed> files = arriving;
            arriving = new ArrayList<>();
            onManifest(part.generation(), part.packHash(), files);
        }
    }

    private static void onManifest(int newGeneration, String packHash, List<AssetNetwork.Listed> files) {
        waitingForList = -1;
        generation = newGeneration;
        manifestToken++;
        INCOMING.clear();
        pending = List.of();
        if (files.isEmpty()) {
            if (active != null && overridesOthers(active)) apply(null, "", false, null);
            return;
        }
        long total = 0;
        for (AssetNetwork.Listed f : files) {
            total += f.size();
            if (!PackAssets.valid(f.path()) || !PackTextures.hex40(f.hash()) || f.size() <= 0
                || f.size() > PackAssets.MAX_FILE || total > PackAssets.MAX_TOTAL) {
                Apoli.LOGGER.warn("[Apoli] The server's data pack asset list is not usable ({}); it was ignored.", f.path());
                return;
            }
        }
        if (!PackTextures.hex40(packHash)) return;
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        int token = ++manifestToken;
        CompletableFuture.supplyAsync(() -> findInstalled(manager, files), Util.backgroundExecutor())
            .handleAsync((installed, error) -> {
                if (token == manifestToken) accept(files, packHash, installed == null ? Set.of() : installed);
                return null;
            }, Minecraft.getInstance());
    }

    private static Set<String> findInstalled(ResourceManager manager, List<AssetNetwork.Listed> files) {
        Set<String> same = new HashSet<>();
        for (AssetNetwork.Listed f : files) {
            Resource top = topElsewhere(manager, f.path());
            if (top != null && sameBytes(top, f)) same.add(f.path());
        }
        if (same.isEmpty()) return same;
        Set<String> listed = new HashSet<>(files.size() * 2);
        for (AssetNetwork.Listed f : files) listed.add(f.path());
        for (AssetNetwork.Listed f : files) {
            String path = f.path();
            if (!path.endsWith(".mcmeta") || !same.contains(path)) continue;
            String base = path.substring(0, path.length() - ".mcmeta".length());
            if (listed.contains(base) && !same.contains(base)) same.remove(path);
        }
        return same;
    }

    private static @Nullable Resource topElsewhere(ResourceManager manager, String path) {
        ResourceLocation id = id(path);
        if (id == null) return null;
        try {
            List<Resource> stack = manager.getResourceStack(id);
            for (int i = stack.size() - 1; i >= 0; i--) {
                Resource resource = stack.get(i);
                if (!PACK_NAME.equals(resource.sourcePackId())) return resource;
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    private static boolean sameBytes(Resource resource, AssetNetwork.Listed f) {
        try (InputStream in = resource.open()) {
            byte[] data = in.readNBytes(f.size() + 1);
            return data.length == f.size() && PackTextures.sha1(data).equals(f.hash());
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static void accept(List<AssetNetwork.Listed> all, String packHash, Set<String> installed) {
        if (installed.isEmpty()) {
            accept(all, packHash);
            return;
        }
        Apoli.LOGGER.info("[Apoli] {} of {} data pack asset file(s) are already installed by a mod or resource pack and are not downloaded.",
            installed.size(), all.size());
        List<AssetNetwork.Listed> files = new ArrayList<>(all.size() - installed.size());
        for (AssetNetwork.Listed f : all) {
            if (!installed.contains(f.path())) files.add(f);
        }
        if (files.isEmpty()) {
            if (active != null && overridesOthers(active)) apply(null, "", false, null);
            return;
        }
        accept(files, listHash(files));
    }

    private static String listHash(List<AssetNetwork.Listed> files) {
        StringBuilder all = new StringBuilder();
        for (AssetNetwork.Listed f : files) all.append(f.path()).append('\0').append(f.hash()).append('\n');
        return PackTextures.sha1(all.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void accept(List<AssetNetwork.Listed> files, String packHash) {
        if (packHash.equals(activeHash)) return;
        if (packHash.equals(rejectedHash)) {
            Apoli.LOGGER.warn("[Apoli] The server's data pack assets broke a resource reload earlier and are not applied again until the game restarts.");
            return;
        }
        pending = files;
        pendingHash = packHash;
        List<String> missing = new ArrayList<>();
        Set<String> requestedHashes = new HashSet<>();
        for (AssetNetwork.Listed f : pending) {
            if (cached(f)) continue;
            if (requestedHashes.add(f.hash())) {
                INCOMING.put(f.path(), new Incoming(f));
                missing.add(f.path());
            }
        }
        if (missing.isEmpty()) {
            finish();
            return;
        }
        if (Replays.active()) {
            applyCached(missing.size());
            return;
        }
        Apoli.LOGGER.info("[Apoli] Downloading {} data pack asset file(s) from the server.", missing.size());
        for (int from = 0; from < missing.size(); from += AssetNetwork.REQUEST_BATCH) {
            ClientPlayNetworking.send(new AssetNetwork.Request(generation, from == 0,
                List.copyOf(missing.subList(from, Math.min(missing.size(), from + AssetNetwork.REQUEST_BATCH)))));
        }
    }

    private static boolean cached(AssetNetwork.Listed f) {
        Path file = cacheFile(f.hash());
        try {
            return Files.isRegularFile(file) && Files.size(file) == f.size();
        } catch (IOException e) {
            return false;
        }
    }

    private static void applyCached(int missing) {
        Apoli.LOGGER.warn("[Apoli] {} data pack asset file(s) used in this replay are not on this computer, so some models and textures can be missing. Joining the recorded world or server once downloads them.",
            missing);
        List<AssetNetwork.Listed> list = new ArrayList<>();
        Map<ResourceLocation, Path> files = new HashMap<>();
        for (AssetNetwork.Listed f : pending) {
            ResourceLocation id = id(f.path());
            if (id == null || !cached(f)) continue;
            list.add(f);
            files.put(id, cacheFile(f.hash()));
        }
        if (!files.isEmpty()) apply(files, listHash(list), overridesOthers(files), null);
    }

    private static void onChunk(AssetNetwork.Chunk chunk) {
        if (chunk.generation() != generation) return;
        Incoming incoming = INCOMING.get(chunk.path());
        if (incoming == null) return;
        byte[] slice = chunk.data();
        if (incoming.data == null) incoming.data = new byte[incoming.listed.size()];
        if (chunk.offset() != incoming.received || slice.length > incoming.data.length - incoming.received) {
            abandon("out of order");
            return;
        }
        System.arraycopy(slice, 0, incoming.data, incoming.received, slice.length);
        incoming.received += slice.length;
        if (incoming.received < incoming.data.length) return;
        INCOMING.remove(chunk.path());
        String hash = incoming.listed.hash();
        if (!PackTextures.sha1(incoming.data).equals(hash)) {
            abandon("damaged file " + chunk.path());
            return;
        }
        try {
            Path file = cacheFile(hash);
            Files.createDirectories(file.getParent());
            Files.write(file, incoming.data);
        } catch (IOException e) {
            abandon(e.toString());
            return;
        }
        if (INCOMING.isEmpty()) finish();
    }

    private static void abandon(String why) {
        Apoli.LOGGER.warn("[Apoli] Data pack assets were not applied: {}.", why);
        INCOMING.clear();
        pending = List.of();
    }

    private static void finish() {
        Map<ResourceLocation, Path> files = new HashMap<>();
        for (AssetNetwork.Listed f : pending) {
            ResourceLocation id = id(f.path());
            if (id != null) files.put(id, cacheFile(f.hash()));
        }
        String hash = pendingHash;
        List<AssetNetwork.Listed> list = pending;
        pending = List.of();
        apply(files, hash, overridesOthers(files), list);
    }

    private static boolean overridesOthers(Map<ResourceLocation, Path> files) {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        for (ResourceLocation id : files.keySet()) {
            if (id.getPath().startsWith("lang/")) return true;
            for (Resource resource : manager.getResourceStack(id)) {
                if (!PACK_NAME.equals(resource.sourcePackId())) return true;
            }
        }
        return false;
    }

    private static void apply(@Nullable Map<ResourceLocation, Path> files, String hash, boolean overrides,
                              @Nullable List<AssetNetwork.Listed> list) {
        if (hash.equals(activeHash)) return;
        active = files;
        activeHash = hash;
        activeOverrides = overrides;
        remember(null);
        Apoli.LOGGER.info("[Apoli] {} data pack assets; reloading resources.", files == null ? "Removing" : "Applying " + files.size());
        reloadUntilApplied(hash, list, 2);
    }

    private static void reloadUntilApplied(String hash, @Nullable List<AssetNetwork.Listed> list, int attempts) {
        Minecraft client = Minecraft.getInstance();
        client.reloadResourcePacks().thenRun(() -> client.execute(() -> {
            if (!hash.equals(activeHash)) return;
            boolean wanted = active != null;
            boolean loaded = client.getResourcePackRepository().getSelectedIds().contains(PACK_NAME);
            if (wanted != loaded) {
                if (attempts > 1) reloadUntilApplied(hash, list, attempts - 1);
            } else if (list != null) {
                remember(list);
            }
        }));
    }
}
