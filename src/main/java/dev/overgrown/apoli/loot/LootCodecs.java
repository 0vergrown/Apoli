package dev.overgrown.apoli.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntries;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.NumberProviders;

import java.util.List;
import java.util.Optional;

public final class LootCodecs {
    public static final Codec<LootPool> POOL = LootPool.CODEC;
    public static final Codec<LootPoolEntryContainer> ENTRY = LootPoolEntries.CODEC;
    public static final Codec<LootItemFunction> FUNCTION = LootItemFunctions.ROOT_CODEC;
    public static final Codec<LootItemCondition> CONDITION = LootItemCondition.DIRECT_CODEC;
    public static final Codec<NumberProvider> NUMBER = NumberProviders.CODEC;

    private LootCodecs() {}

    public static <A> MapCodec<List<A>> list(String name, Codec<A> element) {
        return LoggedOptionalField.strict(name, SingleOrList.of(element))
            .xmap(value -> value.orElse(List.of()), value -> value.isEmpty() ? Optional.empty() : Optional.of(value));
    }
}
