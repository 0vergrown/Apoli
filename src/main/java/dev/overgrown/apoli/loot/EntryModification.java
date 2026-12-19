package dev.overgrown.apoli.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.List;
import java.util.Optional;

public record EntryModification(
    LootSelector entry,
    Optional<LootPoolEntryContainer> replace,
    Optional<Integer> weight,
    Optional<Integer> quality,
    List<LootItemCondition> addConditions,
    List<LootItemFunction> addFunctions,
    boolean placeholders
) {
    public static final Codec<EntryModification> CODEC = RecordCodecBuilder.<EntryModification>create(i -> i.group(
        LootSelector.CODEC.fieldOf("entry").forGetter(EntryModification::entry),
        LoggedOptionalField.strict("replace", LootCodecs.ENTRY).forGetter(EntryModification::replace),
        LoggedOptionalField.strict("weight", Codec.INT).forGetter(EntryModification::weight),
        LoggedOptionalField.strict("quality", Codec.INT).forGetter(EntryModification::quality),
        LootCodecs.list("add_conditions", LootCodecs.CONDITION).forGetter(EntryModification::addConditions),
        LootCodecs.list("add_functions", LootCodecs.FUNCTION).forGetter(EntryModification::addFunctions)
    ).apply(i, EntryModification::new)).flatXmap(EntryModification::validate, DataResult::success);

    public EntryModification(LootSelector entry, Optional<LootPoolEntryContainer> replace, Optional<Integer> weight,
                             Optional<Integer> quality, List<LootItemCondition> addConditions,
                             List<LootItemFunction> addFunctions) {
        this(entry, replace, weight, quality, addConditions, addFunctions,
            replace.isPresent() && LootEntries.hasPlaceholder(replace.get()));
    }

    private static DataResult<EntryModification> validate(EntryModification modification) {
        if (modification.replace.isEmpty() && modification.weight.isEmpty() && modification.quality.isEmpty()
            && modification.addConditions.isEmpty() && modification.addFunctions.isEmpty()) {
            return DataResult.error(() -> "This entry change has nothing to do. Give it 'replace', 'weight', 'quality', "
                + "'add_conditions' or 'add_functions'.");
        }
        return DataResult.success(modification);
    }

    public LootPoolEntryContainer apply(LootPoolEntryContainer target, LootTable previous) {
        LootPoolEntryContainer result = target;
        if (this.replace.isPresent()) {
            result = this.placeholders ? LootEntries.bind(this.replace.get(), previous) : this.replace.get();
        }
        return ModifiedLootEntry.of(result,
            this.weight.orElse(ModifiedLootEntry.UNSET),
            this.quality.orElse(ModifiedLootEntry.UNSET),
            this.addConditions,
            this.addFunctions);
    }
}
