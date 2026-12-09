package dev.overgrown.apoli.packassets;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.mixin.packassets.FileResourcesSupplierAccessor;
import dev.overgrown.apoli.mixin.packassets.PackAccessor;
import dev.overgrown.apoli.mixin.packassets.PathResourcesSupplierAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

public final class PackAssets {
    private PackAssets() {}

    public static final int MAX_TOTAL = 250 * 1024 * 1024;
    public static final int MAX_FILE = MAX_TOTAL;
    public static final int MAX_COUNT = 16384;

    private record Stored(AssetNetwork.Listed listed, byte[] data) {}

    private static final class Collected {
        final Map<String, Stored> files = new TreeMap<>();
        final PackAssetsConfig limits;
        long bytes;
        boolean full;

        Collected(PackAssetsConfig limits) {
            this.limits = limits;
        }
    }

    private static volatile Map<String, Stored> stored = Map.of();
    private static volatile String packHash = "";
    private static volatile int generation;
    private static volatile boolean stale = true;
    private static volatile long storedBytes;
    private static final Outbox<String> OUTBOX = new Outbox<>("data pack assets", AssetNetwork.Chunk::new);

    public static void init() {
        PayloadTypeRegistry.playS2C().register(AssetNetwork.Manifest.TYPE, AssetNetwork.Manifest.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(AssetNetwork.Chunk.TYPE, AssetNetwork.Chunk.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(AssetNetwork.Request.TYPE, AssetNetwork.Request.STREAM_CODEC);
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return Apoli.id("data_pack_assets");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                stale = true;
            }
        });
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> sendManifest(player));
        ServerTickEvents.END_SERVER_TICK.register(server -> OUTBOX.tick(server.getPlayerList().getPlayers(), generation));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            server.execute(() -> OUTBOX.forget(id));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            OUTBOX.clear();
            stored = Map.of();
            stale = true;
        });
        ServerPlayNetworking.registerGlobalReceiver(AssetNetwork.Request.TYPE,
            (request, context) -> onRequest(context.player(), request));
    }

    private static void load(MinecraftServer server) {
        PackAssetsConfig config = PackAssetsConfig.get();
        Collected found = new Collected(config);
        List<String> sources = new ArrayList<>();
        for (Pack pack : config.dataPackAssets()
            ? server.getPackRepository().getSelectedPacks() : List.<Pack>of()) {
            if (found.full) break;
            int sent = 0;
            try {
                Pack.ResourcesSupplier resources = ((PackAccessor) pack).apoli$resources();
                if (resources instanceof PathPackResources.PathResourcesSupplier folder) {
                    Path root = ((PathResourcesSupplierAccessor) folder).apoli$content();
                    if (root.getFileSystem() == FileSystems.getDefault()) sent = collect(root.resolve("assets"), found);
                } else if (resources instanceof FilePackResources.FileResourcesSupplier file) {
                    try (FileSystem zip = FileSystems.newFileSystem(((FileResourcesSupplierAccessor) file).apoli$content().toPath())) {
                        sent = collect(zip.getPath("assets"), found);
                    }
                }
            } catch (IOException | RuntimeException e) {
                Apoli.LOGGER.warn("[Apoli] Could not read the assets of data pack {}: {}", pack.getId(), e.toString());
            }
            if (sent > 0) sources.add(pack.getId());
        }
        StringBuilder all = new StringBuilder();
        for (Stored s : found.files.values()) {
            all.append(s.listed().path()).append('\0').append(s.listed().hash()).append('\n');
        }
        stored = found.files;
        storedBytes = found.bytes;
        packHash = found.files.isEmpty() ? "" : PackTextures.sha1(all.toString().getBytes(StandardCharsets.UTF_8));
        generation++;
        if (!found.files.isEmpty()) Apoli.LOGGER.info("[Apoli] Loaded {} data pack asset file(s), {} KB, from {}.", found.files.size(), found.bytes / 1024, String.join(", ", sources));
    }

    private static int collect(Path assets, Collected out) throws IOException {
        if (!Files.isDirectory(assets)) return 0;
        List<Path> files;
        try (Stream<Path> walk = Files.walk(assets)) {
            files = walk.filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)).sorted().toList();
        }
        int sent = 0;
        for (Path file : files) {
            String path = assets.relativize(file).toString().replace('\\', '/');
            if (!valid(path)) {
                Apoli.LOGGER.warn("[Apoli] Data pack asset {} has a name the game cannot use and is not sent.", path);
                continue;
            }
            long size = Files.size(file);
            if (size == 0) continue;
            if (size > out.limits.dataPackAssetsMaxFileBytes()) {
                Apoli.LOGGER.warn("[Apoli] Data pack asset {} is larger than {} MB and is not sent.", path, out.limits.dataPackAssetsMaxFileMb());
                continue;
            }
            Stored previous = out.files.get(path);
            long without = out.bytes - (previous == null ? 0 : previous.data().length);
            if (previous == null && out.files.size() >= out.limits.dataPackAssetsMaxFiles()) {
                Apoli.LOGGER.warn("[Apoli] More than {} data pack asset files; {} and the rest are not sent.", out.limits.dataPackAssetsMaxFiles(), path);
                out.full = true;
                return sent;
            }
            if (without + size > out.limits.dataPackAssetsMaxTotalBytes()) {
                Apoli.LOGGER.warn("[Apoli] Data pack assets add up to more than {} MB; {} and the rest are not sent.",
                    out.limits.dataPackAssetsMaxTotalMb(), path);
                out.full = true;
                return sent;
            }
            byte[] data = Files.readAllBytes(file);
            out.bytes = without + data.length;
            out.files.put(path, new Stored(new AssetNetwork.Listed(path, PackTextures.sha1(data), data.length), data));
            sent++;
        }
        return sent;
    }

    public static boolean valid(String path) {
        int slash = path.indexOf('/');
        return slash > 0 && slash < path.length() - 1 && path.length() <= AssetNetwork.MAX_PATH
            && ResourceLocation.tryBuild(path.substring(0, slash), path.substring(slash + 1)) != null;
    }

    private static void sendManifest(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null || player.connection == null || !ServerPlayNetworking.canSend(player, AssetNetwork.Manifest.TYPE)) return;
        if (stale) {
            stale = false;
            load(server);
        }
        List<AssetNetwork.Listed> list = new ArrayList<>(stored.size());
        for (Stored s : stored.values()) list.add(s.listed());
        OUTBOX.reset(player.getUUID());
        int from = 0;
        do {
            int to = Math.min(list.size(), from + AssetNetwork.MANIFEST_BATCH);
            ServerPlayNetworking.send(player, new AssetNetwork.Manifest(generation, packHash, from == 0, to == list.size(),
                List.copyOf(list.subList(from, to))));
            from = to;
        } while (from < list.size());
    }

    private static void onRequest(ServerPlayer player, AssetNetwork.Request request) {
        if (request.generation() != generation) return;
        Map<String, byte[]> files = new HashMap<>();
        Map<String, Stored> current = stored;
        for (String path : request.paths()) {
            Stored s = current.get(path);
            if (s != null) files.put(path, s.data());
        }
        OUTBOX.request(player, generation, request.first(), request.paths(), files, 2 * storedBytes + Outbox.CHUNK, MAX_COUNT);
    }
}
