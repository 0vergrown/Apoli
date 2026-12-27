package dev.overgrown.apoli.client.render;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import dev.overgrown.apoli.Apoli;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.BiFunction;

final class LazyAssets<T> {
    private final String kind;
    private final String[] prefixes;
    private final String[] suffixes;
    private final BiFunction<ResourceLocation, Dynamic<JsonElement>, T> parser;
    private final Map<ResourceLocation, FutureTask<T>> prepared = new HashMap<>();

    LazyAssets(String kind, String[] prefixes, String[] suffixes, BiFunction<ResourceLocation, Dynamic<JsonElement>, T> parser) {
        this.kind = kind;
        this.prefixes = prefixes;
        this.suffixes = suffixes;
        this.parser = parser;
    }

    void clear() {
        for (FutureTask<T> task : this.prepared.values()) {
            task.cancel(false);
        }
        this.prepared.clear();
    }

    List<Runnable> prepare(Collection<ResourceLocation> ids) {
        this.prepared.keySet().retainAll(ids);
        List<Runnable> work = new ArrayList<>(ids.size());
        for (ResourceLocation id : ids) {
            if (this.prepared.containsKey(id)) continue;
            FutureTask<T> task = new FutureTask<>(() -> read(id));
            this.prepared.put(id, task);
            work.add(task);
        }
        return work;
    }

    @Nullable
    T take(ResourceLocation id) {
        FutureTask<T> task = this.prepared.remove(id);
        if (task == null) return read(id);
        task.run();
        try {
            return task.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return read(id);
        } catch (ExecutionException | CancellationException e) {
            return read(id);
        }
    }

    @Nullable
    private T read(ResourceLocation id) {
        ResourceManager manager = Minecraft.getInstance().getResourceManager();
        for (String prefix : this.prefixes) {
            for (String suffix : this.suffixes) {
                Optional<Resource> found = manager.getResource(id.withPath(path -> prefix + path + suffix));
                if (found.isEmpty()) continue;
                try (Reader reader = found.get().openAsReader()) {
                    return this.parser.apply(id, new Dynamic<>(JsonOps.INSTANCE, JsonParser.parseReader(reader)));
                } catch (Exception e) {
                    Apoli.LOGGER.error("[Apoli] Failed to load {} {}: {}", this.kind, id, e.getMessage());
                    return null;
                }
            }
        }
        return null;
    }
}
