package dev.overgrown.apoli.loot;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;

public final class ModifiedLootEntry extends LootPoolEntryContainer {
    public static final int UNSET = Integer.MIN_VALUE;

    private final LootPoolEntryContainer delegate;
    private final List<LootItemCondition> addedConditions;
    private final int weight;
    private final int quality;
    private final List<LootItemFunction> addedFunctions;
    @Nullable
    private final BiFunction<ItemStack, LootContext, ItemStack> function;
    private final boolean reshaped;
    private final boolean fixed;
    private final int fixedWeight;
    private final int fixedQuality;
    @Nullable
    private volatile Expanded last;

    private ModifiedLootEntry(LootPoolEntryContainer delegate, int weight, int quality,
                              List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(LootStructure.conditionArray(conditions));
        this.delegate = delegate;
        this.addedConditions = conditions;
        this.weight = weight;
        this.quality = quality;
        this.addedFunctions = functions;
        this.function = functions.isEmpty() ? null : LootStructure.compose(functions);
        this.reshaped = weight != UNSET || quality != UNSET || !functions.isEmpty();
        if (delegate instanceof LootPoolSingletonContainer singleton) {
            this.fixed = true;
            this.fixedWeight = weight != UNSET ? weight : LootStructure.weight(singleton);
            this.fixedQuality = quality != UNSET ? quality : LootStructure.quality(singleton);
        } else {
            this.fixed = false;
            this.fixedWeight = 0;
            this.fixedQuality = 0;
        }
    }

    public static LootPoolEntryContainer of(LootPoolEntryContainer entry, int weight, int quality,
                                            List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        if (weight == UNSET && quality == UNSET && conditions.isEmpty() && functions.isEmpty()) return entry;
        if (entry instanceof ModifiedLootEntry modified) {
            return new ModifiedLootEntry(modified.delegate,
                weight != UNSET ? weight : modified.weight,
                quality != UNSET ? quality : modified.quality,
                LootStructure.concat(modified.addedConditions, conditions),
                LootStructure.concat(modified.addedFunctions, functions));
        }
        return new ModifiedLootEntry(entry, weight, quality, conditions, functions);
    }

    public static LootPoolEntryContainer unwrap(LootPoolEntryContainer entry) {
        return entry instanceof ModifiedLootEntry modified ? modified.delegate : entry;
    }

    public LootPoolEntryContainer delegate() {
        return this.delegate;
    }

    public ModifiedLootEntry withDelegate(LootPoolEntryContainer delegate) {
        return new ModifiedLootEntry(delegate, this.weight, this.quality, this.addedConditions, this.addedFunctions);
    }

    @Override
    public LootPoolEntryType getType() {
        return this.delegate.getType();
    }

    @Override
    public boolean expand(LootContext context, Consumer<LootPoolEntry> consumer) {
        if (!this.canRun(context)) return false;
        if (!this.reshaped) return this.delegate.expand(context, consumer);
        return this.delegate.expand(context, entry -> consumer.accept(this.expanded(entry)));
    }

    private LootPoolEntry expanded(LootPoolEntry source) {
        Expanded cached = this.last;
        if (cached != null && cached.source == source) return cached;
        cached = new Expanded(source);
        this.last = cached;
        return cached;
    }

    private final class Expanded implements LootPoolEntry {
        private final LootPoolEntry source;

        private Expanded(LootPoolEntry source) {
            this.source = source;
        }

        @Override
        public int getWeight(float luck) {
            if (weight == UNSET && quality == UNSET) return this.source.getWeight(luck);
            if (fixed) return Math.max(Mth.floor(fixedWeight + fixedQuality * luck), 0);
            int base = weight != UNSET ? weight : this.source.getWeight(0.0F);
            if (quality != UNSET) return Math.max(Mth.floor(base + quality * luck), 0);
            return Math.max(base + this.source.getWeight(luck) - this.source.getWeight(0.0F), 0);
        }

        @Override
        public void createItemStack(Consumer<ItemStack> consumer, LootContext context) {
            this.source.createItemStack(function == null ? consumer : LootItemFunction.decorate(function, consumer, context), context);
        }
    }
}
