package dev.overgrown.apoli.loot;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.access.KeyedLootTable;
import dev.overgrown.apoli.mixin.loot.CompositeEntryBaseAccessor;
import dev.overgrown.apoli.mixin.loot.LootItemAccessor;
import dev.overgrown.apoli.mixin.loot.LootPoolEntryContainerAccessor;
import dev.overgrown.apoli.mixin.loot.LootPoolSingletonContainerAccessor;
import dev.overgrown.apoli.mixin.loot.LootTableAccessor;
import dev.overgrown.apoli.mixin.loot.LootTableReferenceAccessor;
import dev.overgrown.apoli.mixin.loot.TagEntryAccessor;
import net.minecraft.core.Holder;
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
import net.minecraft.world.level.storage.loot.entries.LootTableReference;
import net.minecraft.world.level.storage.loot.entries.SequentialEntry;
import net.minecraft.world.level.storage.loot.entries.TagEntry;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

public final class LootStructure {
    public static final ResourceLocation REPLACED_TABLE = Apoli.id("replaced_loot_table");

    private LootStructure() {}

    public static List<LootPool> pools(LootTable table) {
        return Arrays.asList(((LootTableAccessor) table).apoli$pools());
    }

    public static List<LootItemFunction> functions(LootTable table) {
        return Arrays.asList(table.functions);
    }

    public static LootTable table(LootTable shape, List<LootPool> pools, List<LootItemFunction> functions) {
        LootTable.Builder builder = LootTable.lootTable().setParamSet(shape.getParamSet());
        ResourceLocation sequence = ((LootTableAccessor) shape).apoli$randomSequence();
        if (sequence != null) builder.setRandomSequence(sequence);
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
        LootTable table = context.getResolver().getLootTable(id);
        return table == LootTable.EMPTY ? null : table;
    }

    public static List<LootPoolEntryContainer> entries(LootPool pool) {
        return Arrays.asList(pool.entries);
    }

    public static List<LootItemCondition> conditions(LootPool pool) {
        return Arrays.asList(pool.conditions);
    }

    public static List<LootItemFunction> functions(LootPool pool) {
        return Arrays.asList(pool.functions);
    }

    public static NumberProvider rolls(LootPool pool) {
        return pool.rolls;
    }

    public static NumberProvider bonusRolls(LootPool pool) {
        return pool.bonusRolls;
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
            return Arrays.asList(((CompositeEntryBaseAccessor) entry).apoli$children());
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
        return Arrays.asList(((LootPoolEntryContainerAccessor) entry).apoli$conditions());
    }

    public static int weight(LootPoolSingletonContainer entry) {
        return ((LootPoolSingletonContainerAccessor) entry).apoli$weight();
    }

    public static int quality(LootPoolSingletonContainer entry) {
        return ((LootPoolSingletonContainerAccessor) entry).apoli$quality();
    }

    @Nullable
    public static Holder<Item> item(LootPoolEntryContainer entry) {
        return entry instanceof LootItem item ? ((LootItemAccessor) item).apoli$item().builtInRegistryHolder() : null;
    }

    @Nullable
    public static TagKey<Item> tag(LootPoolEntryContainer entry) {
        return entry instanceof TagEntry tag ? ((TagEntryAccessor) tag).apoli$tag() : null;
    }

    @Nullable
    public static ResourceLocation tableId(LootPoolEntryContainer entry) {
        return entry instanceof LootTableReference reference ? ((LootTableReferenceAccessor) reference).apoli$name() : null;
    }

    public static boolean isPlaceholder(LootPoolEntryContainer entry) {
        return entry instanceof LootTableReference reference
            && REPLACED_TABLE.equals(((LootTableReferenceAccessor) reference).apoli$name());
    }

    public static LootPoolEntryContainer bound(LootPoolEntryContainer placeholder, LootTable table) {
        LootPoolSingletonContainer source = (LootPoolSingletonContainer) placeholder;
        return new BoundLootTableEntry(table, weight(source), quality(source),
            ((LootPoolEntryContainerAccessor) source).apoli$conditions(),
            ((LootPoolSingletonContainerAccessor) source).apoli$functions());
    }

    @SuppressWarnings("unchecked")
    public static BiFunction<ItemStack, LootContext, ItemStack> compose(List<LootItemFunction> functions) {
        return LootItemFunctions.compose(functions.toArray(new BiFunction[0]));
    }

    public static LootItemCondition[] conditionArray(List<LootItemCondition> conditions) {
        return conditions.toArray(new LootItemCondition[0]);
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
