package dev.overgrown.apoli.enchantment;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class IdSet<T> {
    private final ResourceKey<? extends Registry<T>> registry;
    @Nullable
    private final TagKey<T> tag;
    private final List<ResourceKey<T>> ids;

    private IdSet(ResourceKey<? extends Registry<T>> registry, @Nullable TagKey<T> tag, List<ResourceKey<T>> ids) {
        this.registry = registry;
        this.tag = tag;
        this.ids = ids;
    }

    public static <T> IdSet<T> of(ResourceKey<? extends Registry<T>> registry, List<ResourceKey<T>> ids) {
        return new IdSet<>(registry, null, List.copyOf(ids));
    }

    public static <T> IdSet<T> tag(TagKey<T> tag) {
        return new IdSet<>(tag.registry(), tag, List.of());
    }

    public static <T> Codec<IdSet<T>> codec(ResourceKey<? extends Registry<T>> registry) {
        Codec<IdSet<T>> single = Codec.STRING.comapFlatMap(text -> parse(registry, text), IdSet::single);
        Codec<IdSet<T>> list = ResourceLocation.CODEC.listOf().xmap(
            ids -> new IdSet<>(registry, null, ids.stream().map(id -> ResourceKey.create(registry, id)).toList()),
            set -> set.ids.stream().map(ResourceKey::location).toList());
        return Codec.either(single, list).xmap(
            either -> either.map(set -> set, set -> set),
            set -> set.tag != null || set.ids.size() == 1 ? Either.left(set) : Either.right(set));
    }

    private static <T> DataResult<IdSet<T>> parse(ResourceKey<? extends Registry<T>> registry, String text) {
        if (text.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(text.substring(1));
            if (id == null) return DataResult.error(() -> "Not a valid tag: " + text);
            return DataResult.success(new IdSet<>(registry, TagKey.create(registry, id), List.of()));
        }
        ResourceLocation id = ResourceLocation.tryParse(text);
        if (id == null) return DataResult.error(() -> "Not a valid resource location: " + text);
        return DataResult.success(new IdSet<>(registry, null, List.of(ResourceKey.create(registry, id))));
    }

    private String single() {
        return tag != null ? "#" + tag.location() : ids.get(0).location().toString();
    }

    public ResourceKey<? extends Registry<T>> registry() {
        return registry;
    }

    public Optional<TagKey<T>> tagKey() {
        return Optional.ofNullable(tag);
    }

    public List<ResourceKey<T>> ids() {
        return ids;
    }

    public boolean contains(Holder<T> holder) {
        if (tag != null) return holder.is(tag);
        for (int i = 0; i < ids.size(); i++) {
            if (holder.is(ids.get(i))) return true;
        }
        return false;
    }

    public List<Holder<T>> resolve(Registry<T> lookup) {
        if (tag != null) {
            List<Holder<T>> out = new ArrayList<>();
            lookup.getTag(tag).ifPresent(named -> named.forEach(out::add));
            return out;
        }
        List<Holder<T>> out = new ArrayList<>(ids.size());
        for (ResourceKey<T> id : ids) lookup.getHolder(id).ifPresent(out::add);
        return out;
    }

    public Optional<Holder<T>> randomElement(Registry<T> lookup, RandomSource random) {
        List<Holder<T>> all = resolve(lookup);
        return all.isEmpty() ? Optional.empty() : Optional.of(all.get(random.nextInt(all.size())));
    }

    @Override
    public String toString() {
        return tag != null ? "#" + tag.location() : ids.toString();
    }
}
