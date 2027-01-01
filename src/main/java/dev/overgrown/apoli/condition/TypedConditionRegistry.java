package dev.overgrown.apoli.condition;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.alias.AliasRegistry;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.alias.AliasingOptions;
import dev.overgrown.apoli.alias.DefaultInjectingMapCodec;
import dev.overgrown.apoli.alias.NamespaceAlias;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.answer.KnownBy;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TypedConditionRegistry<CTX> {
    private static final String OWN_TYPES = "dev.overgrown.apoli.";

    private final String groupName;
    private final Map<ResourceLocation, Entry<CTX, ?>> byId = new HashMap<>();
    private final AliasRegistry aliases = new AliasRegistry();
    private final Map<ResourceLocation, Map<String, String>> aliasDefaults = new HashMap<>();

    private final Map<ResourceLocation, KnownBy> knownBy = new HashMap<>();
    private final Set<ResourceLocation> costly = new HashSet<>();
    private final Set<ResourceLocation> combining = new HashSet<>();

    public TypedConditionRegistry(String groupName) {
        this.groupName = groupName;
    }

    public void markKnownBy(KnownBy who, String... paths) {
        for (String path : paths) knownBy.put(Apoli.id(path), who);
    }

    public void markCostly(String... paths) {
        for (String path : paths) costly.add(Apoli.id(path));
    }

    public void markCombining(ResourceLocation... ids) {
        combining.addAll(List.of(ids));
    }

    public KnownBy knownBy(ResourceLocation id) {
        return knownBy.getOrDefault(id, KnownBy.EVERYONE);
    }

    public boolean costly(ResourceLocation id) {
        return costly.contains(id);
    }

    public boolean combines(ResourceLocation id) {
        return combining.contains(id);
    }

    public String groupName() {
        return groupName;
    }

    public AliasRegistry aliases() {
        return aliases;
    }

    public ResourceLocation resolveId(ResourceLocation id) {
        ResourceLocation typeResolved = aliases.resolve(id);
        if (byId.containsKey(typeResolved)) return typeResolved;
        if (NamespaceAlias.hasAlias(id.getNamespace())) {
            return aliases.resolve(NamespaceAlias.resolve(id));
        }
        return typeResolved;
    }

    public <C> ConditionType<CTX, C> register(ResourceLocation id, ConditionType<CTX, C> type) {
        return register(id, type, AliasingOptions.NONE);
    }

    public <C> ConditionType<CTX, C> register(ResourceLocation id, ConditionType<CTX, C> type, AliasingOptions opts) {
        if (byId.containsKey(id)) {
            throw new IllegalStateException("Duplicate " + groupName + " condition: " + id);
        }
        ConditionType<CTX, C> wrapped = opts.fieldAliases().isEmpty()
            ? type
            : new WrappedFieldAlias<>(type, opts.fieldAliases());
        byId.put(id, new Entry<>(wrapped, opts));
        if (!type.getClass().getName().startsWith(OWN_TYPES)) knownBy.putIfAbsent(id, KnownBy.HOLDER);
        for (ResourceLocation old : opts.typeAliases()) {
            aliases.registerTypeAlias(old, id);
        }
        aliasDefaults.putAll(opts.typeAliasDefaults());
        return wrapped;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public MapCodec<?> applyAliasDefaults(ResourceLocation originalId, MapCodec<?> codec) {
        Map<String, String> defaults = aliasDefaults.get(originalId);
        if (defaults == null && NamespaceAlias.hasAlias(originalId.getNamespace())) {
            defaults = aliasDefaults.get(NamespaceAlias.resolve(originalId));
        }
        if (defaults == null || defaults.isEmpty()) return codec;
        return DefaultInjectingMapCodec.wrap((MapCodec) codec, defaults);
    }

    public @Nullable ConditionType<CTX, ?> get(ResourceLocation id) {
        Entry<CTX, ?> e = byId.get(aliases.resolve(id));
        if (e != null) return e.type;
        if (NamespaceAlias.hasAlias(id.getNamespace())) {
            e = byId.get(aliases.resolve(NamespaceAlias.resolve(id)));
            if (e != null) return e.type;
        }
        return null;
    }

    public Map<ResourceLocation, Entry<CTX, ?>> view() {
        return Map.copyOf(byId);
    }

    public record Entry<CTX, C>(ConditionType<CTX, C> type, AliasingOptions aliases) {}

    private record WrappedFieldAlias<CTX, C>(
        ConditionType<CTX, C> delegate, Map<String, String> oldToNew
    ) implements ConditionType<CTX, C> {
        @Override
        public com.mojang.serialization.MapCodec<C> codec() {
            return AliasingMapCodec.wrap(delegate.codec(), oldToNew);
        }

        @Override
        public boolean test(C config, CTX ctx) {
            return delegate.test(config, ctx);
        }
    }
}
