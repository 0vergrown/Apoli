package dev.overgrown.apoli.brewing;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class BrewingCodecs {
    private BrewingCodecs() {}

    private record Range(Optional<Integer> min, Optional<Integer> max) {}

    private static final Codec<Range> RANGE = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("min", Codec.INT).forGetter(Range::min),
        LoggedOptionalField.strict("max", Codec.INT).forGetter(Range::max)
    ).apply(i, Range::new));

    public static final Codec<MinMaxBounds.Ints> INTS = Codec.either(Codec.INT, RANGE)
        .comapFlatMap(BrewingCodecs::toInts, BrewingCodecs::fromInts);

    public static final Codec<HolderSet<Potion>> POTIONS = Codec.either(Codec.STRING, Codec.STRING.listOf())
        .comapFlatMap(BrewingCodecs::toPotions, BrewingCodecs::fromPotions);

    public static final Codec<Ingredient> INGREDIENT = Codec.PASSTHROUGH
        .comapFlatMap(BrewingCodecs::toIngredient, ingredient -> new Dynamic<>(JsonOps.INSTANCE, ingredient.toJson()));

    public static <A> MapCodec<A> optional(String name, Codec<A> codec, A fallback) {
        return LoggedOptionalField.strict(name, codec)
            .xmap(value -> value.orElse(fallback), value -> Objects.equals(value, fallback) ? Optional.empty() : Optional.of(value));
    }

    private static DataResult<MinMaxBounds.Ints> toInts(Either<Integer, Range> either) {
        Optional<Integer> exact = either.left();
        if (exact.isPresent()) return DataResult.success(MinMaxBounds.Ints.exactly(exact.get()));
        Range range = either.right().orElseThrow();
        if (range.min().isPresent() && range.max().isPresent()) {
            int min = range.min().get();
            int max = range.max().get();
            if (min > max) return DataResult.error(() -> "Swapped min and max: " + min + " and " + max);
            return DataResult.success(MinMaxBounds.Ints.between(min, max));
        }
        if (range.min().isPresent()) return DataResult.success(MinMaxBounds.Ints.atLeast(range.min().get()));
        if (range.max().isPresent()) return DataResult.success(MinMaxBounds.Ints.atMost(range.max().get()));
        return DataResult.success(MinMaxBounds.Ints.ANY);
    }

    private static Either<Integer, Range> fromInts(MinMaxBounds.Ints ints) {
        Integer min = ints.getMin();
        Integer max = ints.getMax();
        if (min != null && min.equals(max)) return Either.left(min);
        return Either.right(new Range(Optional.ofNullable(min), Optional.ofNullable(max)));
    }

    private static DataResult<HolderSet<Potion>> toPotions(Either<String, List<String>> either) {
        Optional<String> single = either.left();
        if (single.isPresent() && single.get().startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(single.get().substring(1));
            if (tag == null) return DataResult.error(() -> "Not a valid tag: " + single.get());
            return DataResult.success(BuiltInRegistries.POTION.getOrCreateTag(TagKey.create(Registries.POTION, tag)));
        }
        List<String> ids = either.map(List::of, list -> list);
        List<Holder<Potion>> holders = new ArrayList<>(ids.size());
        for (String raw : ids) {
            ResourceLocation id = ResourceLocation.tryParse(raw);
            if (id == null) return DataResult.error(() -> "Not a valid resource location: " + raw);
            Optional<Holder.Reference<Potion>> holder = BuiltInRegistries.POTION.getHolder(ResourceKey.create(Registries.POTION, id));
            if (holder.isEmpty()) return DataResult.error(() -> "Unknown potion: " + id);
            holders.add(holder.get());
        }
        return DataResult.success(HolderSet.direct(holders));
    }

    private static Either<String, List<String>> fromPotions(HolderSet<Potion> potions) {
        return potions.unwrap().map(tag -> Either.left("#" + tag.location()), list -> {
            List<String> ids = new ArrayList<>(list.size());
            for (Holder<Potion> holder : list) {
                holder.unwrapKey().ifPresent(key -> ids.add(key.location().toString()));
            }
            return Either.right(ids);
        });
    }

    private static DataResult<Ingredient> toIngredient(Dynamic<?> dynamic) {
        Optional<String> single = dynamic.asString().result();
        if (single.isPresent()) return fromIds(List.of(single.get()));
        Optional<List<String>> ids = Codec.STRING.listOf().parse(dynamic).result();
        if (ids.isPresent()) return fromIds(ids.get());
        JsonElement json = dynamic.convert(JsonOps.INSTANCE).getValue();
        try {
            return DataResult.success(Ingredient.fromJson(json, false));
        } catch (RuntimeException e) {
            return DataResult.error(() -> "Not a valid ingredient: " + e.getMessage());
        }
    }

    private static DataResult<Ingredient> fromIds(List<String> ids) {
        if (ids.isEmpty()) return DataResult.error(() -> "Item list cannot be empty");
        if (ids.size() == 1 && ids.get(0).startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(ids.get(0).substring(1));
            if (tag == null) return DataResult.error(() -> "Not a valid tag: " + ids.get(0));
            return DataResult.success(Ingredient.of(TagKey.create(Registries.ITEM, tag)));
        }
        ItemLike[] items = new ItemLike[ids.size()];
        for (int i = 0; i < items.length; i++) {
            String raw = ids.get(i);
            if (raw.startsWith("#")) return DataResult.error(() -> "A tag can't be part of a list of items: " + raw);
            ResourceLocation id = ResourceLocation.tryParse(raw);
            if (id == null) return DataResult.error(() -> "Not a valid resource location: " + raw);
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isEmpty() || item.get() == Items.AIR) return DataResult.error(() -> "Unknown item: " + id);
            items[i] = item.get();
        }
        return DataResult.success(Ingredient.of(items));
    }
}
