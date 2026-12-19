package dev.overgrown.apoli.enchantment;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.datafixers.util.Pair;
import dev.overgrown.apoli.enchantment.providers.EnchantmentProvider;
import dev.overgrown.apoli.loader.JsonDataFiles;
import dev.overgrown.apoli.loader.LoadProblems;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class EnchantmentRuntime {
    private static final Logger LOG = LogUtils.getLogger();

    public record Definition(ResourceLocation id, JsonElement json, EnchantmentData data) {}

    private static List<Definition> definitions = List.of();
    private static List<Definition> previousDefinitions = List.of();
    private static Map<ResourceLocation, EnchantmentProvider> providers = Map.of();
    private static Map<ResourceLocation, EnchantmentProvider> previousProviders = Map.of();
    private static Set<ResourceLocation> dataIds = Set.of();
    private static final Set<Enchantment> ATTACHED = Collections.newSetFromMap(new IdentityHashMap<>());
    private static EnchantmentNetworking.SyncEnchantmentsPacket payload = new EnchantmentNetworking.SyncEnchantmentsPacket(List.of());

    private EnchantmentRuntime() {}

    public static Set<ResourceLocation> dataIds() {
        return dataIds;
    }

    public static EnchantmentNetworking.SyncEnchantmentsPacket payload() {
        return payload;
    }

    @Nullable
    public static EnchantmentProvider provider(ResourceLocation id) {
        return providers.get(id);
    }

    public static void stage(ResourceManager resourceManager, RegistryAccess registries) {
        previousDefinitions = definitions;
        previousProviders = providers;
        RegistryOps<JsonElement> ops = ops(registries);
        definitions = loadDefinitions(resourceManager, ops);
        providers = loadProviders(resourceManager, ops);
        install(definitions);
    }

    public static void finishReload(boolean success) {
        if (!success && previousDefinitions != definitions) {
            definitions = previousDefinitions;
            providers = previousProviders;
            install(definitions);
        }
        previousDefinitions = definitions;
        previousProviders = providers;
    }

    public static void clear() {
        definitions = List.of();
        previousDefinitions = List.of();
        providers = Map.of();
        previousProviders = Map.of();
        install(List.of());
    }

    public static void installFromServer(List<EnchantmentNetworking.ClientEnchantmentData> entries, RegistryAccess registries) {
        RegistryOps<JsonElement> ops = ops(registries);
        List<Definition> parsed = new ArrayList<>(entries.size());
        for (EnchantmentNetworking.ClientEnchantmentData entry : entries) {
            JsonElement json = com.google.gson.JsonParser.parseString(entry.json());
            DataResult<EnchantmentData> result = EnchantmentData.CODEC.parse(ops, json);
            if (result.error().isPresent()) {
                LOG.error("[Apoli] Could not read the server's enchantment {}: {}", entry.id(), result.error().get().message());
                continue;
            }
            parsed.add(new Definition(entry.id(), json, result.result().orElseThrow()));
        }
        definitions = List.copyOf(parsed);
        previousDefinitions = definitions;
        install(definitions);
        RuntimeEnchantmentRegistry registry = (RuntimeEnchantmentRegistry) BuiltInRegistries.ENCHANTMENT;
        for (EnchantmentNetworking.ClientEnchantmentData entry : entries) {
            if (entry.networkId() < 0) continue;
            if (!(BuiltInRegistries.ENCHANTMENT.get(entry.id()) instanceof DataEnchantment enchantment)) continue;
            if (registry.apoli$placeDataAt(enchantment, entry.networkId())) continue;
            LOG.warn("[Apoli] Enchantment {} could not take the server's id {}, so enchanting table hints may show the wrong name.",
                entry.id(), entry.networkId());
        }
    }

    private static void install(List<Definition> source) {
        RuntimeEnchantmentRegistry registry = (RuntimeEnchantmentRegistry) BuiltInRegistries.ENCHANTMENT;
        Set<ResourceLocation> keep = new HashSet<>();
        for (Definition definition : source) {
            if (BuiltInRegistries.ENCHANTMENT.get(definition.id()) instanceof DataEnchantment existing
                && BuiltInRegistries.ENCHANTMENT.getId(existing) >= 0) {
                keep.add(definition.id());
            }
        }
        for (Enchantment enchantment : ATTACHED) ((EnchantmentDataAccess) enchantment).apoli$setData(null);
        ATTACHED.clear();
        registry.apoli$unregisterData(keep);
        Set<ResourceLocation> runtime = new HashSet<>();
        boolean ticking = false;
        Map<ResourceLocation, Definition> seen = new HashMap<>();
        Set<Enchantment> claimed = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Definition> ordered = new ArrayList<>(source);
        ordered.sort(Comparator.comparing(definition -> EnchantmentAliases.target(definition.id()) != null));
        for (Definition definition : ordered) {
            if (seen.putIfAbsent(definition.id(), definition) != null) continue;
            Enchantment target = BuiltInRegistries.ENCHANTMENT.get(definition.id());
            if (target == null) target = registry.apoli$registerData(new DataEnchantment(definition.id()));
            if (!claimed.add(target)) continue;
            if (target instanceof DataEnchantment data) runtime.add(data.id);
            EnchantmentData data = definition.data();
            ((EnchantmentDataAccess) target).apoli$setData(data);
            data.bind(target);
            ATTACHED.add(target);
            if (data.effects().has(EnchantmentEffectComponents.TICK)) ticking = true;
        }
        dataIds = Set.copyOf(runtime);
        EnchantmentEngine.refresh(!ATTACHED.isEmpty(), ticking);
        payload = EnchantmentNetworking.SyncEnchantmentsPacket.of(source);
    }

    private static List<Definition> loadDefinitions(ResourceManager resourceManager, DynamicOps<JsonElement> ops) {
        if (!EnchantmentConfig.get().enabled()) return List.of();
        Map<ResourceLocation, JsonDataFiles.Version> versions = JsonDataFiles.loadByPriority(resourceManager, "enchantment", LOG);
        Decoder<EnchantmentData> decoder = strict(EnchantmentData.CODEC);
        List<Definition> loaded = new ArrayList<>(versions.size());
        for (Map.Entry<ResourceLocation, JsonDataFiles.Version> entry : versions.entrySet()) {
            JsonDataFiles.Version version = entry.getValue();
            LoadProblems.parse("enchantment", entry.getKey(), version.source(), "$", decoder, new Dynamic<>(ops, version.json()))
                .ifPresent(data -> loaded.add(new Definition(entry.getKey(), version.json(), data)));
        }
        loaded.sort(Comparator.comparing(definition -> definition.id().toString()));
        if (!loaded.isEmpty()) LOG.info("[Apoli] Loaded {} data-driven enchantment(s).", loaded.size());
        return List.copyOf(loaded);
    }

    private static Map<ResourceLocation, EnchantmentProvider> loadProviders(ResourceManager resourceManager, DynamicOps<JsonElement> ops) {
        if (!EnchantmentConfig.get().enabled()) return Map.of();
        Map<ResourceLocation, JsonDataFiles.Version> versions = JsonDataFiles.loadByPriority(resourceManager, "enchantment_provider", LOG);
        Decoder<EnchantmentProvider> decoder = strict(EnchantmentProvider.CODEC);
        Map<ResourceLocation, EnchantmentProvider> loaded = new HashMap<>(versions.size());
        for (Map.Entry<ResourceLocation, JsonDataFiles.Version> entry : versions.entrySet()) {
            JsonDataFiles.Version version = entry.getValue();
            LoadProblems.parse("enchantment provider", entry.getKey(), version.source(), "$", decoder, new Dynamic<>(ops, version.json()))
                .ifPresent(provider -> loaded.put(entry.getKey(), provider));
        }
        return Map.copyOf(loaded);
    }

    static JsonElement clientJson(JsonElement json) {
        if (!json.isJsonObject()) return json;
        JsonObject source = json.getAsJsonObject();
        JsonObject out = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            if (!entry.getKey().equals("effects")) out.add(entry.getKey(), entry.getValue());
        }
        JsonElement effects = source.get("effects");
        if (effects != null && effects.isJsonObject()) {
            JsonObject kept = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : effects.getAsJsonObject().entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                EffectComponent<?> component = id == null ? null : EnchantmentEffectComponents.byId(id);
                if (component != null && component.client()) kept.add(entry.getKey(), entry.getValue());
            }
            if (kept.size() > 0) out.add("effects", kept);
        }
        return out;
    }

    private static RegistryOps<JsonElement> ops(RegistryAccess registries) {
        return RegistryOps.create(JsonOps.INSTANCE, new RegistryOps.RegistryInfoLookup() {
            @Override
            public <E> Optional<RegistryOps.RegistryInfo<E>> lookup(ResourceKey<? extends Registry<? extends E>> key) {
                return registries.registry(key).map(registry ->
                    new RegistryOps.RegistryInfo<>(registry.asLookup(), registry.asTagAddingLookup(), registry.registryLifecycle()));
            }
        });
    }

    private static <A> Decoder<A> strict(Decoder<A> decoder) {
        return new Decoder<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                DataResult<Pair<A, T>> result = decoder.decode(ops, input);
                if (result.error().isEmpty()) return result;
                String message = result.error().get().message();
                return DataResult.error(() -> message);
            }
        };
    }
}
