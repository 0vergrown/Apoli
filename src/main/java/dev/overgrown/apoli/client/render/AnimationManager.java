package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.client.model.BedrockAnimation;
import dev.overgrown.apoli.client.model.BedrockAnimationParser;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AnimationManager implements SimpleSynchronousResourceReloadListener {
    public static final AnimationManager INSTANCE = new AnimationManager();

    private static final String PREFIX = "animations";
    private static final String[] PREFIXES = {PREFIX + "/", "geckolib/" + PREFIX + "/"};
    private static final String[] SUFFIXES = {".animation.json", ".json"};
    private static final Map<ResourceLocation, Map<String, BedrockAnimation>> FILES = new HashMap<>();
    private static final Map<ResourceLocation, Set<String>> WARNED = new HashMap<>();
    private static final LazyAssets<Map<String, BedrockAnimation>> SOURCE =
        new LazyAssets<>("animation file", PREFIXES, SUFFIXES, BedrockAnimationParser::parse);

    private static int epoch;

    private AnimationManager() {}

    @Override
    public ResourceLocation getFabricId() {
        return Apoli.id("custom_model_animations");
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        forget();
    }

    static void forget() {
        epoch++;
        SOURCE.clear();
        FILES.clear();
        WARNED.clear();
        AnimationPlayer.clearWarnings();
    }

    static int epoch() {
        return epoch;
    }

    static List<Runnable> prepare(Collection<ResourceLocation> files) {
        return SOURCE.prepare(files.stream().filter(file -> !FILES.containsKey(file)).map(AnimationManager::name).toList());
    }

    @Nullable
    private static ResourceLocation strip(ResourceLocation file) {
        String path = file.getPath();
        if (!path.startsWith(PREFIX + "/")) return null;
        String trimmed = path.substring(PREFIX.length() + 1);
        for (String suffix : SUFFIXES) {
            if (trimmed.endsWith(suffix)) {
                return file.withPath(trimmed.substring(0, trimmed.length() - suffix.length()));
            }
        }
        return null;
    }

    private static ResourceLocation name(ResourceLocation file) {
        ResourceLocation stripped = strip(file);
        return stripped == null ? file : stripped;
    }

    @Nullable
    public static BedrockAnimation get(ResourceLocation file, @Nullable String name) {
        Map<String, BedrockAnimation> animations = FILES.get(file);
        if (animations == null) animations = load(file);
        if (animations.isEmpty()) {
            warnMissing(file, name, null);
            return null;
        }
        if (name == null) return animations.values().iterator().next();
        BedrockAnimation found = animations.get(name);
        if (found == null) warnMissing(file, name, animations);
        return found;
    }

    private static Map<String, BedrockAnimation> load(ResourceLocation file) {
        Map<String, BedrockAnimation> animations = SOURCE.take(name(file));
        if (animations == null) animations = Map.of();
        FILES.put(file, animations);
        return animations;
    }

    private static void warnMissing(ResourceLocation file, @Nullable String name,
                                    @Nullable Map<String, BedrockAnimation> available) {
        Set<String> seen = WARNED.computeIfAbsent(file, key -> new HashSet<>(2));
        if (!seen.add(name == null ? "" : name)) return;
        if (available == null) {
            Apoli.LOGGER.warn("[Apoli] No animation file '{}' is loaded, so nothing will play. "
                + "It is expected at assets/{}/animations/{}.animation.json inside an enabled resource pack.",
                file, file.getNamespace(), file.getPath());
            return;
        }
        Apoli.LOGGER.warn("[Apoli] Animation file '{}' has no clip called '{}', so nothing will play. It contains: {}",
            file, name, available.keySet());
    }
}
