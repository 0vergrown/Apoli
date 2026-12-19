package dev.overgrown.apoli.loot;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;

import java.util.List;
import java.util.Optional;

public final class LootCodecs {
    public static final Codec<LootPool> POOL = vanilla(LootPool.class, "loot pool");
    public static final Codec<LootPoolEntryContainer> ENTRY = vanilla(LootPoolEntryContainer.class, "loot pool entry");
    public static final Codec<LootItemFunction> FUNCTION = vanilla(LootItemFunction.class, "loot function");
    public static final Codec<LootItemCondition> CONDITION = vanilla(LootItemCondition.class, "loot condition");
    public static final Codec<NumberProvider> NUMBER = vanilla(NumberProvider.class, "number provider");

    private LootCodecs() {}

    public static <A> MapCodec<List<A>> list(String name, Codec<A> element) {
        return LoggedOptionalField.strict(name, SingleOrList.of(element))
            .xmap(value -> value.orElse(List.of()), value -> value.isEmpty() ? Optional.empty() : Optional.of(value));
    }

    private static <T> Codec<T> vanilla(Class<T> type, String what) {
        return Codec.PASSTHROUGH.comapFlatMap(input -> {
            JsonElement json = input.convert(JsonOps.INSTANCE).getValue();
            try {
                T value = LootDataType.TABLE.parser().fromJson(json, type);
                return value == null ? DataResult.error(() -> "Expected a " + what) : DataResult.success(value);
            } catch (RuntimeException e) {
                String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                return DataResult.error(() -> "Not a valid " + what + ": " + reason);
            }
        }, value -> new Dynamic<>(JsonOps.INSTANCE, LootDataType.TABLE.parser().toJsonTree(value)));
    }
}
