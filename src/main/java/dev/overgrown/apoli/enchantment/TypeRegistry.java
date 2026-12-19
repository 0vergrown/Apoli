package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class TypeRegistry<T> {
    private final String what;
    private final Map<ResourceLocation, Codec<? extends T>> byId = new LinkedHashMap<>();
    private final Map<ResourceLocation, MapCodec<? extends T>> mapCodecs = new LinkedHashMap<>();
    private final Map<MapCodec<? extends T>, ResourceLocation> byCodec = new IdentityHashMap<>();
    private final Codec<T> codec;

    public TypeRegistry(String what, Function<T, MapCodec<? extends T>> codecOf) {
        this.what = what;
        this.codec = ResourceLocation.CODEC.partialDispatch("type", value -> idOf(codecOf.apply(value)), this::find);
    }

    public <C extends MapCodec<? extends T>> C register(ResourceLocation id, C codec) {
        if (byId.containsKey(id)) return codec;
        byId.put(id, codec.codec());
        mapCodecs.put(id, codec);
        byCodec.putIfAbsent(codec, id);
        return codec;
    }

    public boolean contains(ResourceLocation id) {
        return byId.containsKey(id);
    }

    public Set<ResourceLocation> ids() {
        return byId.keySet();
    }

    public Optional<MapCodec<? extends T>> mapCodec(ResourceLocation id) {
        return Optional.ofNullable(mapCodecs.get(id));
    }

    public Codec<T> codec() {
        return codec;
    }

    private DataResult<ResourceLocation> idOf(MapCodec<? extends T> codec) {
        ResourceLocation id = byCodec.get(codec);
        return id == null ? DataResult.error(() -> "Unregistered " + what + " type") : DataResult.success(id);
    }

    private DataResult<Codec<? extends T>> find(ResourceLocation id) {
        Codec<? extends T> found = byId.get(id);
        return found == null ? DataResult.error(() -> "Unknown " + what + " type: " + id) : DataResult.success(found);
    }
}
