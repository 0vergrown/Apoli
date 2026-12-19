package dev.overgrown.apoli.brewing;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

public final class ContextNumberLoader extends SimplePreparableReloadListener<ContextNumberLoader.Loaded> {
    private static final FileToIdConverter INTS = FileToIdConverter.json("context_int_provider");
    private static final FileToIdConverter FLOATS = FileToIdConverter.json("context_float_provider");
    private static final ResourceLocation CONSTANT = ResourceLocation.withDefaultNamespace("constant");
    private static final Codec<Integer> INT_VALUE = constant(Codec.INT);
    private static final Codec<Float> FLOAT_VALUE = constant(Codec.FLOAT);

    public record Loaded(Map<ResourceLocation, Integer> ints, Map<ResourceLocation, Float> floats) {}

    private static <N extends Number> Codec<N> constant(Codec<N> number) {
        Codec<N> typed = RecordCodecBuilder.<Pair<ResourceLocation, N>>create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(Pair::getFirst),
            number.fieldOf("value").forGetter(Pair::getSecond)
        ).apply(i, Pair::of)).comapFlatMap(
            pair -> CONSTANT.equals(pair.getFirst())
                ? DataResult.success(pair.getSecond())
                : DataResult.error(() -> "Apoli on this version only reads minecraft:constant, not " + pair.getFirst()),
            value -> Pair.of(CONSTANT, value));
        return Codec.either(number, typed).xmap(either -> either.map(value -> value, value -> value), Either::left);
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return new Loaded(load(manager, INTS, INT_VALUE, "context_int_provider"),
            load(manager, FLOATS, FLOAT_VALUE, "context_float_provider"));
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
        ContextNumbers.install(loaded.ints(), loaded.floats());
    }

    private static <N> Map<ResourceLocation, N> load(ResourceManager manager, FileToIdConverter files, Codec<N> codec, String folder) {
        Map<ResourceLocation, N> values = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> entry : files.listMatchingResources(manager).entrySet()) {
            ResourceLocation id = files.fileToId(entry.getKey());
            JsonElement json;
            try (Reader reader = entry.getValue().openAsReader()) {
                json = JsonParser.parseReader(reader);
            } catch (Exception e) {
                Apoli.LOGGER.error("[Apoli] Couldn't read {} {}: {}", folder, id, e.getMessage());
                continue;
            }
            codec.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> Apoli.LOGGER.warn("[Apoli] {} {} is not a constant number, so anything that refers to it uses its default. {}", folder, id, error))
                .ifPresent(value -> values.put(id, value));
        }
        return values;
    }
}
