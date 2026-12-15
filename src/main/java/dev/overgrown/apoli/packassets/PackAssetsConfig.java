package dev.overgrown.apoli.packassets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public record PackAssetsConfig(boolean dataPackTextures, boolean dataPackAssets, int dataPackAssetsMaxTotalMb,
                               int dataPackAssetsMaxFileMb, int dataPackAssetsMaxFiles) {
    private static final Gson PRINTER = new GsonBuilder().setPrettyPrinting().create();
    private static final PackAssetsConfig DEFAULTS = new PackAssetsConfig(true, true, 64, 16, 4096);
    private static final String[] KEYS = {"data_pack_textures", "data_pack_assets", "data_pack_assets_max_total_mb",
        "data_pack_assets_max_file_mb", "data_pack_assets_max_files"};

    private static final Codec<PackAssetsConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("data_pack_textures", true).forGetter(PackAssetsConfig::dataPackTextures),
        Codec.BOOL.optionalFieldOf("data_pack_assets", true).forGetter(PackAssetsConfig::dataPackAssets),
        Codec.INT.optionalFieldOf("data_pack_assets_max_total_mb", 64).forGetter(PackAssetsConfig::dataPackAssetsMaxTotalMb),
        Codec.INT.optionalFieldOf("data_pack_assets_max_file_mb", 16).forGetter(PackAssetsConfig::dataPackAssetsMaxFileMb),
        Codec.INT.optionalFieldOf("data_pack_assets_max_files", 4096).forGetter(PackAssetsConfig::dataPackAssetsMaxFiles)
    ).apply(i, PackAssetsConfig::new));

    private static volatile PackAssetsConfig instance;

    public static PackAssetsConfig get() {
        PackAssetsConfig local = instance;
        if (local == null) {
            synchronized (PackAssetsConfig.class) {
                local = instance;
                if (local == null) instance = local = load();
            }
        }
        return local;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("apoli-pack-assets.json");
    }

    private static PackAssetsConfig load() {
        Path path = path();
        if (Files.exists(path)) {
            try {
                JsonElement json = JsonParser.parseString(Files.readString(path));
                PackAssetsConfig loaded = CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> Apoli.LOGGER.warn("[Apoli] apoli-pack-assets.json: {}", err))
                    .orElse(null);
                if (loaded != null) {
                    loaded = loaded.clamped();
                    for (String key : KEYS) {
                        if (!json.getAsJsonObject().has(key)) {
                            loaded.save();
                            break;
                        }
                    }
                    return loaded;
                }
            } catch (Exception e) {
                Apoli.LOGGER.warn("[Apoli] Could not read apoli-pack-assets.json; using defaults", e);
            }
            return DEFAULTS;
        }
        DEFAULTS.save();
        return DEFAULTS;
    }

    public long dataPackAssetsMaxTotalBytes() {
        return dataPackAssetsMaxTotalMb * 1024L * 1024L;
    }

    public long dataPackAssetsMaxFileBytes() {
        return dataPackAssetsMaxFileMb * 1024L * 1024L;
    }

    private PackAssetsConfig clamped() {
        int totalMb = Math.max(1, Math.min(dataPackAssetsMaxTotalMb, PackAssets.MAX_TOTAL / (1024 * 1024)));
        int fileMb = Math.max(1, Math.min(dataPackAssetsMaxFileMb, totalMb));
        int files = Math.max(1, Math.min(dataPackAssetsMaxFiles, PackAssets.MAX_COUNT));
        if (totalMb == dataPackAssetsMaxTotalMb && fileMb == dataPackAssetsMaxFileMb && files == dataPackAssetsMaxFiles) return this;
        Apoli.LOGGER.warn("[Apoli] apoli-pack-assets.json: data pack asset limits must be 1-{} MB in total, 1 MB up to that total per file "
            + "and 1-{} files; using {} MB, {} MB and {} files.", PackAssets.MAX_TOTAL / (1024 * 1024), PackAssets.MAX_COUNT, totalMb, fileMb, files);
        return new PackAssetsConfig(dataPackTextures, dataPackAssets, totalMb, fileMb, files);
    }

    private void save() {
        try {
            Path path = path();
            Files.createDirectories(path.getParent());
            JsonObject json = new JsonObject();
            json.addProperty("data_pack_textures", dataPackTextures);
            json.addProperty("data_pack_assets", dataPackAssets);
            json.addProperty("data_pack_assets_max_total_mb", dataPackAssetsMaxTotalMb);
            json.addProperty("data_pack_assets_max_file_mb", dataPackAssetsMaxFileMb);
            json.addProperty("data_pack_assets_max_files", dataPackAssetsMaxFiles);
            Files.writeString(path, PRINTER.toJson(json));
        } catch (Exception e) {
            Apoli.LOGGER.warn("[Apoli] Could not write apoli-pack-assets.json", e);
        }
    }
}
