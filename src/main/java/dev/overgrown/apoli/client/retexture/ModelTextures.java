package dev.overgrown.apoli.client.retexture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.overgrown.apoli.data.TextureKey;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.io.Reader;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The texture names an item's or block's model files use ("layer0", "side", "end", ...) and the textures they point
 * to, read from the model JSON and its parents. Cached until the next resource reload.
 */
public final class ModelTextures {
    private ModelTextures() {}

    private static final Map<Object, Map<String, ResourceLocation>> CACHE = new ConcurrentHashMap<>();

    public static void clear() {
        CACHE.clear();
    }

    public static Map<String, ResourceLocation> of(Item item) {
        return CACHE.computeIfAbsent(item, k -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            Map<String, ResourceLocation> out = new LinkedHashMap<>();
            model(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "item/" + id.getPath()), out);
            return Map.copyOf(out);
        });
    }

    public static Map<String, ResourceLocation> of(Block block) {
        return CACHE.computeIfAbsent(block, k -> {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            Map<String, ResourceLocation> out = new LinkedHashMap<>();
            JsonObject states = read(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "blockstates/" + id.getPath() + ".json"));
            if (states != null) {
                if (states.get("variants") instanceof JsonObject variants) {
                    for (Map.Entry<String, JsonElement> v : variants.entrySet()) models(v.getValue(), out);
                }
                if (states.get("multipart") instanceof JsonArray parts) {
                    for (JsonElement part : parts) {
                        if (part instanceof JsonObject o) models(o.get("apply"), out);
                    }
                }
            }
            return Map.copyOf(out);
        });
    }

    private static void models(JsonElement variant, Map<String, ResourceLocation> out) {
        if (variant instanceof JsonArray list) {
            for (JsonElement e : list) models(e, out);
        } else if (variant instanceof JsonObject o && o.get("model") != null && o.get("model").isJsonPrimitive()) {
            ResourceLocation model = ResourceLocation.tryParse(o.get("model").getAsString());
            if (model != null) model(model, out);
        }
    }

    /** Adds one model's resolved texture names to out, keeping names already there. */
    private static void model(ResourceLocation modelId, Map<String, ResourceLocation> out) {
        Map<String, String> raw = new HashMap<>();
        ResourceLocation current = modelId;
        for (int depth = 0; current != null && depth < 16; depth++) {
            JsonObject json = read(ResourceLocation.fromNamespaceAndPath(current.getNamespace(), "models/" + current.getPath() + ".json"));
            if (json == null) break;
            if (json.get("textures") instanceof JsonObject textures) {
                for (Map.Entry<String, JsonElement> t : textures.entrySet()) {
                    if (t.getValue().isJsonPrimitive()) raw.putIfAbsent(t.getKey(), t.getValue().getAsString());
                }
            }
            current = json.get("parent") != null && json.get("parent").isJsonPrimitive()
                ? ResourceLocation.tryParse(json.get("parent").getAsString()) : null;
        }
        for (String name : raw.keySet()) {
            String value = raw.get(name);
            for (int hops = 0; value != null && value.startsWith("#") && hops < 16; hops++) value = raw.get(value.substring(1));
            if (value == null || value.startsWith("#")) continue;
            ResourceLocation texture = ResourceLocation.tryParse(value);
            if (texture != null) out.putIfAbsent(name, TextureKey.shorten(texture));
        }
    }

    private static JsonObject read(ResourceLocation file) {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        Optional<Resource> resource = manager.getResource(file);
        if (resource.isEmpty()) return null;
        try (Reader reader = resource.get().openAsReader()) {
            return JsonParser.parseReader(reader) instanceof JsonObject o ? o : null;
        } catch (Exception e) {
            return null;
        }
    }
}
