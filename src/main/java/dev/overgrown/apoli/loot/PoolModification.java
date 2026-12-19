package dev.overgrown.apoli.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record PoolModification(
    LootSelector pool,
    Optional<NumberProvider> rolls,
    Optional<NumberProvider> bonusRolls,
    List<LootPoolEntryContainer> addEntries,
    List<LootSelector> removeEntries,
    List<EntryModification> modifyEntries,
    List<LootItemCondition> addConditions,
    List<LootItemFunction> addFunctions,
    boolean placeholders
) {
    public static final Codec<PoolModification> CODEC = RecordCodecBuilder.<PoolModification>create(i -> i.group(
        LootSelector.CODEC.fieldOf("pool").forGetter(PoolModification::pool),
        LoggedOptionalField.strict("rolls", LootCodecs.NUMBER).forGetter(PoolModification::rolls),
        LoggedOptionalField.strict("bonus_rolls", LootCodecs.NUMBER).forGetter(PoolModification::bonusRolls),
        LootCodecs.list("add_entries", LootCodecs.ENTRY).forGetter(PoolModification::addEntries),
        LootCodecs.list("remove_entries", LootSelector.CODEC).forGetter(PoolModification::removeEntries),
        LootCodecs.list("modify_entries", EntryModification.CODEC).forGetter(PoolModification::modifyEntries),
        LootCodecs.list("add_conditions", LootCodecs.CONDITION).forGetter(PoolModification::addConditions),
        LootCodecs.list("add_functions", LootCodecs.FUNCTION).forGetter(PoolModification::addFunctions)
    ).apply(i, PoolModification::new)).flatXmap(PoolModification::validate, DataResult::success);

    public PoolModification(LootSelector pool, Optional<NumberProvider> rolls, Optional<NumberProvider> bonusRolls,
                            List<LootPoolEntryContainer> addEntries, List<LootSelector> removeEntries,
                            List<EntryModification> modifyEntries, List<LootItemCondition> addConditions,
                            List<LootItemFunction> addFunctions) {
        this(pool, rolls, bonusRolls, addEntries, removeEntries, modifyEntries, addConditions, addFunctions,
            anyPlaceholder(addEntries, modifyEntries));
    }

    private static boolean anyPlaceholder(List<LootPoolEntryContainer> entries, List<EntryModification> modifications) {
        for (int i = 0; i < entries.size(); i++) {
            if (LootEntries.hasPlaceholder(entries.get(i))) return true;
        }
        for (int i = 0; i < modifications.size(); i++) {
            if (modifications.get(i).placeholders()) return true;
        }
        return false;
    }

    private static DataResult<PoolModification> validate(PoolModification modification) {
        if (modification.rolls.isEmpty() && modification.bonusRolls.isEmpty() && modification.addEntries.isEmpty()
            && modification.removeEntries.isEmpty() && modification.modifyEntries.isEmpty()
            && modification.addConditions.isEmpty() && modification.addFunctions.isEmpty()) {
            return DataResult.error(() -> "This pool change has nothing to do. Give it 'rolls', 'bonus_rolls', "
                + "'add_entries', 'remove_entries', 'modify_entries', 'add_conditions' or 'add_functions'.");
        }
        return DataResult.success(modification);
    }

    public boolean selects(int index, LootPool pool) {
        return this.pool.isIndex() ? this.pool.index() == index : this.pool.matcher().matchesPool(pool);
    }

    public LootPool apply(LootPool pool, LootTable previous, ResourceLocation table, int poolIndex) {
        List<LootPoolEntryContainer> entries = LootStructure.entries(pool);
        warnMissingEntries(entries.size(), table, poolIndex);
        List<LootPoolEntryContainer> out = new ArrayList<>(entries.size() + this.addEntries.size());
        boolean changed = false;
        for (int i = 0; i < entries.size(); i++) {
            LootPoolEntryContainer entry = entries.get(i);
            LootPoolEntryContainer edited = this.edit(entry, i, previous);
            if (edited != entry) changed = true;
            if (edited != null) out.add(edited);
        }
        if (!this.addEntries.isEmpty()) {
            out.addAll(this.placeholders ? LootEntries.bind(this.addEntries, previous) : this.addEntries);
            changed = true;
        }
        if (!changed && this.rolls.isEmpty() && this.bonusRolls.isEmpty()
            && this.addConditions.isEmpty() && this.addFunctions.isEmpty()) {
            return pool;
        }
        return LootStructure.pool(
            this.rolls.orElse(LootStructure.rolls(pool)),
            this.bonusRolls.orElse(LootStructure.bonusRolls(pool)),
            out,
            LootStructure.concat(LootStructure.conditions(pool), this.addConditions),
            LootStructure.concat(LootStructure.functions(pool), this.addFunctions));
    }

    @Nullable
    private LootPoolEntryContainer edit(LootPoolEntryContainer entry, int index, LootTable previous) {
        LootPoolEntryContainer current = entry;
        for (int i = 0; i < this.removeEntries.size(); i++) {
            LootSelector selector = this.removeEntries.get(i);
            if (selector.isIndex()) {
                if (selector.index() == index) return null;
            } else {
                current = LootEntries.remove(current, selector.matcher());
                if (current == null) return null;
            }
        }
        for (int i = 0; i < this.modifyEntries.size(); i++) {
            EntryModification modification = this.modifyEntries.get(i);
            LootSelector selector = modification.entry();
            if (selector.isIndex()) {
                if (selector.index() == index) current = modification.apply(current, previous);
            } else {
                current = LootEntries.modify(current, selector.matcher(), modification, previous);
            }
        }
        return current;
    }

    private void warnMissingEntries(int size, ResourceLocation table, int poolIndex) {
        for (int i = 0; i < this.removeEntries.size(); i++) {
            LootSelector selector = this.removeEntries.get(i);
            if (selector.isIndex() && selector.index() >= size) LootWarnings.missingEntry(table, poolIndex, selector.index(), size);
        }
        for (int i = 0; i < this.modifyEntries.size(); i++) {
            LootSelector selector = this.modifyEntries.get(i).entry();
            if (selector.isIndex() && selector.index() >= size) LootWarnings.missingEntry(table, poolIndex, selector.index(), size);
        }
    }
}
