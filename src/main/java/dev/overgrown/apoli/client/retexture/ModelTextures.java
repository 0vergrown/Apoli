package dev.overgrown.apoli.client.retexture;

import dev.overgrown.apoli.data.TextureKey;
import dev.overgrown.apoli.mixin.retexture.BlockModelAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.BlockModelDefinition;
import net.minecraft.client.renderer.block.model.MultiVariant;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ModelTextures {
    private ModelTextures() {}

    private static final Map<Object, Map<String, Set<ResourceLocation>>> CACHE = new ConcurrentHashMap<>();

    public static void clear() {
        CACHE.clear();
    }

    public static Map<String, Set<ResourceLocation>> of(Item item) {
        return CACHE.computeIfAbsent(item, k -> {
            Map<String, Set<ResourceLocation>> out = new HashMap<>();
            model(BuiltInRegistries.ITEM.getKey(item).withPrefix("item/"), out);
            return freeze(out);
        });
    }

    public static Map<String, Set<ResourceLocation>> of(Block block) {
        return CACHE.computeIfAbsent(block, k -> {
            Map<String, Set<ResourceLocation>> out = new HashMap<>();
            BlockModelDefinition definition = definition(block);
            if (definition != null) {
                for (MultiVariant variants : definition.getMultiVariants()) {
                    for (Variant variant : variants.getVariants()) model(variant.getModelLocation(), out);
                }
            }
            return freeze(out);
        });
    }

    private static BlockModelDefinition definition(Block block) {
        Optional<Resource> resource = resource(BuiltInRegistries.BLOCK.getKey(block).withPath(path -> "blockstates/" + path + ".json"));
        if (resource.isEmpty()) return null;
        BlockModelDefinition.Context context = new BlockModelDefinition.Context();
        context.setDefinition(block.getStateDefinition());
        try (Reader reader = resource.get().openAsReader()) {
            return BlockModelDefinition.fromStream(context, reader);
        } catch (Exception e) {
            return null;
        }
    }

    private static void model(ResourceLocation modelId, Map<String, Set<ResourceLocation>> out) {
        BlockModel child = load(modelId);
        Set<String> names = new HashSet<>();
        BlockModel current = child;
        for (int depth = 0; current != null && depth < 16; depth++) {
            BlockModelAccessor fields = (BlockModelAccessor) current;
            names.addAll(fields.apoli$textureMap().keySet());
            ResourceLocation parentId = fields.apoli$parentLocation();
            BlockModel parent = parentId == null ? null : load(parentId);
            fields.apoli$setParent(parent);
            current = parent;
        }
        if (child == null) return;
        ResourceLocation missing = MissingTextureAtlasSprite.getLocation();
        for (String name : names) {
            ResourceLocation texture = child.getMaterial(name).texture();
            if (!texture.equals(missing)) out.computeIfAbsent(name, n -> new HashSet<>()).add(TextureKey.shorten(texture));
        }
    }

    private static BlockModel load(ResourceLocation modelId) {
        Optional<Resource> resource = resource(modelId.withPath(path -> "models/" + path + ".json"));
        if (resource.isEmpty()) return null;
        try (Reader reader = resource.get().openAsReader()) {
            return BlockModel.fromStream(reader);
        } catch (Exception e) {
            return null;
        }
    }

    private static Optional<Resource> resource(ResourceLocation file) {
        return Minecraft.getInstance().getResourceManager().getResource(file);
    }

    private static Map<String, Set<ResourceLocation>> freeze(Map<String, Set<ResourceLocation>> out) {
        Map<String, Set<ResourceLocation>> frozen = new HashMap<>();
        out.forEach((name, textures) -> frozen.put(name, Set.copyOf(textures)));
        return Map.copyOf(frozen);
    }
}
