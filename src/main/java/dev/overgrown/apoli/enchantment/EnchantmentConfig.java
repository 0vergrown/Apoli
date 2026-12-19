package dev.overgrown.apoli.enchantment;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public record EnchantmentConfig(boolean enabled) {
    private static final Gson PRINTER = new GsonBuilder().setPrettyPrinting().create();
    private static final EnchantmentConfig DEFAULTS = new EnchantmentConfig(true);

    private static final Codec<EnchantmentConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("enabled", true).forGetter(EnchantmentConfig::enabled)
    ).apply(i, EnchantmentConfig::new));

    private static volatile EnchantmentConfig instance;

    public static EnchantmentConfig get() {
        EnchantmentConfig local = instance;
        if (local == null) {
            synchronized (EnchantmentConfig.class) {
                local = instance;
                if (local == null) instance = local = load();
            }
        }
        return local;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("apoli-enchantments.json");
    }

    private static EnchantmentConfig load() {
        Path path = path();
        if (Files.exists(path)) {
            try {
                JsonElement json = JsonParser.parseString(Files.readString(path));
                EnchantmentConfig loaded = CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(err -> Apoli.LOGGER.warn("[Apoli] apoli-enchantments.json: {}", err))
                    .orElse(null);
                if (loaded != null) return loaded;
            } catch (Exception e) {
                Apoli.LOGGER.warn("[Apoli] Could not read apoli-enchantments.json; using defaults", e);
            }
            return DEFAULTS;
        }
        DEFAULTS.save();
        return DEFAULTS;
    }

    private void save() {
        try {
            Path path = path();
            Files.createDirectories(path.getParent());
            JsonElement json = CODEC.encodeStart(JsonOps.INSTANCE, this)
                .resultOrPartial(err -> Apoli.LOGGER.warn("[Apoli] apoli-enchantments.json: {}", err))
                .orElse(null);
            if (json != null) Files.writeString(path, PRINTER.toJson(json));
        } catch (Exception e) {
            Apoli.LOGGER.warn("[Apoli] Could not write apoli-enchantments.json", e);
        }
    }
}
