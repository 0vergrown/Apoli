package dev.overgrown.apoli.enchantment.loot;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.world.level.storage.loot.LootContext;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

public final class ModernCodecs {
    private ModernCodecs() {}

    private record Range(Optional<Double> min, Optional<Double> max) {}

    private static final Codec<Range> RANGE = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("min", Codec.DOUBLE).forGetter(Range::min),
        LoggedOptionalField.strict("max", Codec.DOUBLE).forGetter(Range::max)
    ).apply(i, Range::new));

    public static final Codec<MinMaxBounds.Doubles> DOUBLES = Codec.either(Codec.DOUBLE, RANGE).comapFlatMap(either -> {
        Optional<Double> exact = either.left();
        if (exact.isPresent()) return DataResult.success(MinMaxBounds.Doubles.exactly(exact.get()));
        Range range = either.right().orElseThrow();
        if (range.min().isPresent() && range.max().isPresent()) {
            if (range.min().get() > range.max().get()) return DataResult.error(() -> "Swapped min and max: " + range.min().get() + " > " + range.max().get());
            return DataResult.success(MinMaxBounds.Doubles.between(range.min().get(), range.max().get()));
        }
        if (range.min().isPresent()) return DataResult.success(MinMaxBounds.Doubles.atLeast(range.min().get()));
        if (range.max().isPresent()) return DataResult.success(MinMaxBounds.Doubles.atMost(range.max().get()));
        return DataResult.success(MinMaxBounds.Doubles.ANY);
    }, bounds -> {
        Double min = bounds.getMin();
        Double max = bounds.getMax();
        if (min != null && min.equals(max)) return Either.left(min);
        return Either.right(new Range(Optional.ofNullable(min), Optional.ofNullable(max)));
    });

    public static final Codec<LootContext.EntityTarget> TARGET = Codec.STRING.comapFlatMap(name -> switch (name) {
        case "this" -> DataResult.success(LootContext.EntityTarget.THIS);
        case "attacker", "killer" -> DataResult.success(LootContext.EntityTarget.KILLER);
        case "direct_attacker", "direct_killer" -> DataResult.success(LootContext.EntityTarget.DIRECT_KILLER);
        case "attacking_player", "killer_player" -> DataResult.success(LootContext.EntityTarget.KILLER_PLAYER);
        default -> DataResult.error(() -> "Unknown entity target: " + name);
    }, target -> switch (target) {
        case THIS -> "this";
        case KILLER -> "attacker";
        case DIRECT_KILLER -> "direct_attacker";
        case KILLER_PLAYER -> "attacking_player";
    });

    public static final Codec<CompoundTag> SNBT = Codec.either(Codec.STRING, CompoundTag.CODEC).comapFlatMap(either -> either.map(text -> {
        try {
            return DataResult.success(TagParser.parseTag(text));
        } catch (CommandSyntaxException e) {
            return DataResult.error(() -> "Not a valid NBT string: " + e.getMessage());
        }
    }, DataResult::success), tag -> Either.left(tag.toString()));

    public static final Codec<StatePropertiesPredicate> STATE = ExtraCodecs.JSON.comapFlatMap(json -> {
        try {
            return DataResult.success(StatePropertiesPredicate.fromJson(json));
        } catch (RuntimeException e) {
            return DataResult.error(() -> "Not a valid state predicate: " + e.getMessage());
        }
    }, StatePropertiesPredicate::serializeToJson);

    private static final Set<String> NESTED_PROVIDERS = Set.of("uniform", "clamped_normal", "trapezoid", "biased_to_bottom", "clamped");

    public static final Codec<ParticleOptions> PARTICLE = upgrading(ParticleTypes.CODEC, ModernCodecs::legacyParticle);

    public static <A> Codec<A> flattened(Codec<A> legacy) {
        return upgrading(legacy, ModernCodecs::nestProviders);
    }

    private static <A> Codec<A> upgrading(Codec<A> legacy, Upgrade upgrade) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                return legacy.decode(ops, upgrade.apply(new Dynamic<>(ops, input)).getValue());
            }

            @Override
            public <T> DataResult<T> encode(A value, DynamicOps<T> ops, T prefix) {
                return legacy.encode(value, ops, prefix);
            }
        };
    }

    private interface Upgrade {
        <T> Dynamic<T> apply(Dynamic<T> input);
    }

    private static Optional<String> vanillaType(Dynamic<?> input) {
        if (input.get("value").get().result().isPresent()) return Optional.empty();
        return input.get("type").asString().result()
            .map(ResourceLocation::tryParse)
            .filter(id -> id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE))
            .map(ResourceLocation::getPath);
    }

    private static <T> Dynamic<T> nestProviders(Dynamic<T> input) {
        Optional<Map<Dynamic<T>, Dynamic<T>>> map = input.getMapValues().result();
        if (map.isPresent()) {
            Map<Dynamic<T>, Dynamic<T>> rebuilt = new LinkedHashMap<>();
            map.get().forEach((key, value) -> rebuilt.put(key, nestProviders(value)));
            Dynamic<T> nested = input.createMap(rebuilt);
            if (!vanillaType(input).filter(NESTED_PROVIDERS::contains).isPresent()) return nested;
            return input.emptyMap().set("type", input.get("type").orElseEmptyMap()).set("value", nested.remove("type"));
        }
        return input.asStreamOpt().result().map(stream -> input.createList(stream.map(ModernCodecs::nestProviders))).orElse(input);
    }

    private static <T> Dynamic<T> legacyParticle(Dynamic<T> input) {
        return vanillaType(input).map(type -> switch (type) {
            case "block", "block_marker", "falling_dust" -> moveToValue(input, "block_state", ModernCodecs::legacyBlockState);
            case "item" -> moveToValue(input, "item", ModernCodecs::legacyItem);
            case "dust_color_transition" -> rename(rename(input, "from_color", "fromColor"), "to_color", "toColor");
            default -> input;
        }).orElse(input);
    }

    private static <T> Dynamic<T> moveToValue(Dynamic<T> input, String field, UnaryOperator<Dynamic<T>> convert) {
        return input.get(field).get().result().map(value -> input.remove(field).set("value", convert.apply(value))).orElse(input);
    }

    private static <T> Dynamic<T> legacyBlockState(Dynamic<T> state) {
        return state.asString().result().map(name -> state.emptyMap().set("Name", state.createString(name))).orElse(state);
    }

    private static <T> Dynamic<T> legacyItem(Dynamic<T> item) {
        Optional<String> id = item.asString().result();
        if (id.isPresent()) return item.emptyMap().set("id", item.createString(id.get())).set("Count", item.createInt(1));
        return item.emptyMap().set("id", item.get("id").orElseEmptyMap()).set("Count", item.createInt(item.get("count").asInt(1)));
    }

    private static <T> Dynamic<T> rename(Dynamic<T> input, String from, String to) {
        return input.get(from).get().result().map(value -> input.remove(from).set(to, value)).orElse(input);
    }

    public static String legacyTarget(String name) {
        return switch (name) {
            case "attacker" -> "killer";
            case "direct_attacker" -> "direct_killer";
            case "attacking_player" -> "killer_player";
            default -> name;
        };
    }
}
