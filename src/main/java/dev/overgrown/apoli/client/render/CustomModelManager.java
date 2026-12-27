package dev.overgrown.apoli.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.client.model.BedrockModelParser;
import dev.overgrown.apoli.client.model.CustomModel;
import dev.overgrown.apoli.client.model.TextureMask;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower.GeometryRender;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CustomModelManager implements SimpleSynchronousResourceReloadListener {
    public static final CustomModelManager INSTANCE = new CustomModelManager();

    private static final String[] PREFIXES = {"geo/", "models/apoli/"};
    private static final String SUFFIX = ".geo.json";
    private static final Map<ResourceLocation, CustomModel> MODELS = new HashMap<>();
    private static final Map<ResourceLocation, CustomModel> UNBOUND = new HashMap<>();
    private static final Map<ResourceLocation, BedrockModelParser.Parsed> MESH_SOURCES = new HashMap<>();
    private static final Map<ResourceLocation, Map<ResourceLocation, CustomModel[]>> MESHED = new HashMap<>();
    private static final Map<ResourceLocation, TextureMask> MASKS = new HashMap<>();
    private static final Set<ResourceLocation> MISSING = new HashSet<>();
    private static final LazyAssets<BedrockModelParser.Parsed> SOURCE = new LazyAssets<>("custom model",
        new String[]{"geo/", "models/apoli/", "geckolib/models/"}, new String[]{SUFFIX}, BedrockModelParser::parse);

    private CustomModelManager() {}

    @Override
    public ResourceLocation getFabricId() {
        return Apoli.id("custom_models");
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        forget();
    }

    static synchronized void forget() {
        MODELS.clear();
        UNBOUND.clear();
        SOURCE.clear();
        MISSING.clear();
        MESH_SOURCES.clear();
        MESHED.clear();
        MASKS.clear();
    }

    static List<Runnable> prepare(Collection<ResourceLocation> models) {
        return SOURCE.prepare(models.stream().filter(id -> !MODELS.containsKey(id)).map(CustomModelManager::name).toList());
    }

    private static ResourceLocation name(ResourceLocation id) {
        String path = id.getPath();
        if (!path.endsWith(SUFFIX)) return id;
        for (String prefix : PREFIXES) {
            if (path.startsWith(prefix)) {
                return id.withPath(path.substring(prefix.length(), path.length() - SUFFIX.length()));
            }
        }
        return id;
    }

    @Nullable
    public static CustomModel get(ResourceLocation id) {
        CustomModel model = MODELS.get(id);
        return model != null ? model : load(id, true);
    }

    @Nullable
    public static CustomModel get(ResourceLocation id, boolean bindBodyParts) {
        if (!bindBodyParts) {
            CustomModel unbound = UNBOUND.get(id);
            if (unbound != null) {
                return unbound;
            }
        }
        CustomModel model = MODELS.get(id);
        return model != null ? model : load(id, bindBodyParts);
    }

    @Nullable
    private static CustomModel load(ResourceLocation id, boolean bindBodyParts) {
        if (MISSING.contains(id)) return null;
        BedrockModelParser.Parsed parsed = SOURCE.take(name(id));
        if (parsed == null) {
            MISSING.add(id);
            Apoli.LOGGER.warn("[Apoli] No custom model '{}' is loaded, so nothing is drawn for it. "
                + "It is expected at assets/{}/geo/{}.geo.json inside an enabled resource pack.",
                id, id.getNamespace(), name(id).getPath());
            return null;
        }
        try {
            CustomModel bound = parsed.bound();
            CustomModel unbound = parsed.unbound();
            MODELS.put(id, bound);
            if (unbound != bound) UNBOUND.put(id, unbound);
            if (parsed.textureMeshes()) keepMeshes(id, parsed);
            return bindBodyParts ? bound : unbound;
        } catch (RuntimeException e) {
            MISSING.add(id);
            Apoli.LOGGER.error("[Apoli] Failed to build custom model {}: {}", id, e.getMessage());
            return null;
        }
    }

    private static synchronized void keepMeshes(ResourceLocation id, BedrockModelParser.Parsed parsed) {
        MESH_SOURCES.put(id, parsed);
    }

    @Nullable
    public static CustomModel get(GeometryRender render, boolean bindBodyParts, @Nullable Entity subject) {
        CustomModel base = get(render.model(), bindBodyParts);
        if (base == null || !base.textureMeshes()) {
            return base;
        }
        ResourceLocation texture = DynamicTextures.resolve(render.texture(), subject);
        if (texture == null) {
            return base;
        }
        CustomModel[] variants = meshed(render.model(), texture);
        if (variants == null) {
            return base;
        }
        return bindBodyParts ? variants[0] : variants[1];
    }

    @Nullable
    private static synchronized CustomModel[] meshed(ResourceLocation model, ResourceLocation texture) {
        Map<ResourceLocation, CustomModel[]> byTexture = MESHED.computeIfAbsent(model, key -> new HashMap<>(4));
        CustomModel[] found = byTexture.get(texture);
        if (found != null) {
            return found;
        }
        BedrockModelParser.Parsed parsed = MESH_SOURCES.computeIfAbsent(model, id -> SOURCE.take(name(id)));
        if (parsed == null) {
            return null;
        }
        TextureMask mask = MASKS.get(texture);
        if (mask == null) {
            mask = readMask(texture);
            MASKS.put(texture, mask);
        }
        found = mask.isEmpty()
            ? new CustomModel[]{parsed.bound(), parsed.unbound()}
            : parsed.variants(mask);
        byTexture.put(texture, found);
        return found;
    }

    private static TextureMask readMask(ResourceLocation texture) {
        Minecraft minecraft = Minecraft.getInstance();
        Optional<Resource> resource = minecraft.getResourceManager().getResource(texture);
        if (resource.isPresent()) {
            try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
                return TextureMask.of(image);
            } catch (IOException | RuntimeException e) {
                Apoli.LOGGER.warn("[Apoli] Couldn't read {} to build texture meshes: {}", texture, e.getMessage());
                return TextureMask.NONE;
            }
        }
        AbstractTexture loaded = minecraft.getTextureManager().getTexture(texture, null);
        if (loaded instanceof DynamicTexture dynamic && dynamic.getPixels() != null) {
            return TextureMask.of(dynamic.getPixels());
        }
        Apoli.LOGGER.warn("[Apoli] Texture meshes are cut from the model's texture, and {} is neither a resource nor a dynamic texture, so they are left out.", texture);
        return TextureMask.NONE;
    }
}
