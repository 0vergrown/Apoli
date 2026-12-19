package dev.overgrown.apoli.loot;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.access.KeyedLootTable;
import dev.overgrown.apoli.mixin.loot.CompositeEntryBaseAccessor;
import dev.overgrown.apoli.mixin.loot.LootItemAccessor;
import dev.overgrown.apoli.mixin.loot.LootPoolAccessor;
import dev.overgrown.apoli.mixin.loot.LootPoolEntryContainerAccessor;
import dev.overgrown.apoli.mixin.loot.LootPoolSingletonContainerAccessor;
import dev.overgrown.apoli.mixin.loot.LootTableAccessor;
import dev.overgrown.apoli.mixin.loot.NestedLootTableAccessor;
import dev.overgrown.apoli.mixin.loot.TagEntryAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry;
import net.minecraft.world.level.storage.loot.entries.EntryGroup;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.entries.SequentialEntry;
import net.minecraft.world.level.storage.loot.entries.TagEntry;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

public final class LootStructure {
    public static final ResourceLocation REPLACED_TABLE = Apoli.id("replaced_loot_table");
    private static final ResourceKey<LootTable> REPLACED_KEY = ResourceKey.create(Registries.LOOT_TABLE, REPLACED_TABLE);

    private LootStructure() {}

    public static List<LootPool> pools(LootTable table) {
        return ((LootTableAccessor) table).apoli$pools();
    }

    public static List<LootItemFunction> functions(LootTable table) {
        return ((LootTableAccessor) table).apoli$functions();
    }

    public static LootTable table(LootTable shape, List<LootPool> pools, List<LootItemFunction> functions) {
        LootTable.Builder builder = LootTable.lootTable().setParamSet(shape.getParamSet());
        Optional<ResourceLocation> sequence = ((LootTableAccessor) shape).apoli$randomSequence();
        if (sequence.isPresent()) builder.setRandomSequence(sequence.get());
        for (int i = 0; i < pools.size(); i++) builder.withPool(new BuiltPool(pools.get(i)));
        for (int i = 0; i < functions.size(); i++) {
            LootItemFunction function = functions.get(i);
            builder.apply(() -> function);
        }
        return builder.build();
    }

    public static LootTable copy(LootTable table) {
        return table(table, pools(table), functions(table));
    }

    public static LootTable rollable(LootTable table) {
        KeyedLootTable keyed = (KeyedLootTable) table;
        return keyed.apoli$key() == null ? table : keyed.apoli$unkeyed();
    }

    @Nullable
    public static LootTable lookup(LootContext context, ResourceLocation id) {
        return context.getResolver().get(Registries.LOOT_TABLE, ResourceKey.create(Registries.LOOT_TABLE, id))
            .map(Holder::value)
            .filter(table -> table != LootTable.EMPTY)
            .orElse(null);
    }

    public static List<LootPoolEntryContainer> entries(LootPool pool) {
        return ((LootPoolAccessor) pool).apoli$entries();
    }

    public static List<LootItemCondition> conditions(LootPool pool) {
        return ((LootPoolAccessor) pool).apoli$conditions();
    }

    public static List<LootItemFunction> functions(LootPool pool) {
        return ((LootPoolAccessor) pool).apoli$functions();
    }

    public static NumberProvider rolls(LootPool pool) {
        return ((LootPoolAccessor) pool).apoli$rolls();
    }

    public static NumberProvider bonusRolls(LootPool pool) {
        return ((LootPoolAccessor) pool).apoli$bonusRolls();
    }

    public static LootPool pool(NumberProvider rolls, NumberProvider bonusRolls, List<LootPoolEntryContainer> entries,
                                List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        LootPool.Builder builder = LootPool.lootPool().setRolls(rolls).setBonusRolls(bonusRolls);
        for (int i = 0; i < entries.size(); i++) builder.add(new BuiltEntry(entries.get(i)));
        for (int i = 0; i < conditions.size(); i++) {
            LootItemCondition condition = conditions.get(i);
            builder.when(() -> condition);
        }
        for (int i = 0; i < functions.size(); i++) {
            LootItemFunction function = functions.get(i);
            builder.apply(() -> function);
        }
        return builder.build();
    }

    @Nullable
    public static List<LootPoolEntryContainer> children(LootPoolEntryContainer entry) {
        if (entry instanceof AlternativesEntry || entry instanceof EntryGroup || entry instanceof SequentialEntry) {
            return ((CompositeEntryBaseAccessor) entry).apoli$children();
        }
        return null;
    }

    public static LootPoolEntryContainer composite(LootPoolEntryContainer shape, List<LootPoolEntryContainer> children) {
        LootPoolEntryContainer.Builder<?>[] built = new LootPoolEntryContainer.Builder<?>[children.size()];
        for (int i = 0; i < built.length; i++) built[i] = new BuiltEntry(children.get(i));
        LootPoolEntryContainer.Builder<?> builder;
        if (shape instanceof AlternativesEntry) builder = AlternativesEntry.alternatives(built);
        else if (shape instanceof EntryGroup) builder = EntryGroup.list(built);
        else builder = SequentialEntry.sequential(built);
        List<LootItemCondition> conditions = conditions(shape);
        for (int i = 0; i < conditions.size(); i++) {
            LootItemCondition condition = conditions.get(i);
            builder.when(() -> condition);
        }
        return builder.build();
    }

    public static List<LootItemCondition> conditions(LootPoolEntryContainer entry) {
        return ((LootPoolEntryContainerAccessor) entry).apoli$conditions();
    }

    public static int weight(LootPoolSingletonContainer entry) {
        return ((LootPoolSingletonContainerAccessor) entry).apoli$weight();
    }

    public static int quality(LootPoolSingletonContainer entry) {
        return ((LootPoolSingletonContainerAccessor) entry).apoli$quality();
    }

    @Nullable
    public static Holder<Item> item(LootPoolEntryContainer entry) {
        return entry instanceof LootItem item ? ((LootItemAccessor) item).apoli$item() : null;
    }

    @Nullable
    public static TagKey<Item> tag(LootPoolEntryContainer entry) {
        return entry instanceof TagEntry tag ? ((TagEntryAccessor) tag).apoli$tag() : null;
    }

    @Nullable
    public static ResourceLocation tableId(LootPoolEntryContainer entry) {
        if (!(entry instanceof NestedLootTable nested)) return null;
        return ((NestedLootTableAccessor) nested).apoli$contents().left().map(ResourceKey::location).orElse(null);
    }

    public static boolean isPlaceholder(LootPoolEntryContainer entry) {
        return entry instanceof NestedLootTable nested
            && ((NestedLootTableAccessor) nested).apoli$contents().left().filter(REPLACED_KEY::equals).isPresent();
    }

    public static LootPoolEntryContainer bound(LootPoolEntryContainer placeholder, LootTable table) {
        LootPoolSingletonContainer source = (LootPoolSingletonContainer) placeholder;
        LootPoolSingletonContainer.Builder<?> builder = NestedLootTable.inlineLootTable(table)
            .setWeight(weight(source))
            .setQuality(quality(source));
        List<LootItemCondition> conditions = conditions(source);
        for (int i = 0; i < conditions.size(); i++) {
            LootItemCondition condition = conditions.get(i);
            builder.when(() -> condition);
        }
        List<LootItemFunction> functions = ((LootPoolSingletonContainerAccessor) source).apoli$functions();
        for (int i = 0; i < functions.size(); i++) {
            LootItemFunction function = functions.get(i);
            builder.apply(() -> function);
        }
        return builder.build();
    }

    public static BiFunction<ItemStack, LootContext, ItemStack> compose(List<LootItemFunction> functions) {
        return LootItemFunctions.compose(functions);
    }

    public static <T> List<T> concat(List<T> first, List<T> second) {
        if (second.isEmpty()) return first;
        if (first.isEmpty()) return second;
        List<T> out = new ArrayList<>(first.size() + second.size());
        out.addAll(first);
        out.addAll(second);
        return List.copyOf(out);
    }

    private static final class BuiltEntry extends LootPoolEntryContainer.Builder<BuiltEntry> {
        private final LootPoolEntryContainer entry;

        private BuiltEntry(LootPoolEntryContainer entry) {
            this.entry = entry;
        }

        @Override
        protected BuiltEntry getThis() {
            return this;
        }

        @Override
        public LootPoolEntryContainer build() {
            return this.entry;
        }
    }

    private static final class BuiltPool extends LootPool.Builder {
        private final LootPool pool;

        private BuiltPool(LootPool pool) {
            this.pool = pool;
        }

        @Override
        public LootPool build() {
            return this.pool;
        }
    }
}
