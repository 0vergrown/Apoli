package dev.overgrown.apoli.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.data.IdOrTag;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;

import java.util.List;
import java.util.Optional;

public record EntryMatcher(
    Optional<IdOrTag<Item>> item,
    Optional<TagKey<Item>> tag,
    Optional<ResourceLocation> lootTable,
    Optional<LootPoolEntryType> type
) {
    public static final Codec<EntryMatcher> CODEC = RecordCodecBuilder.<EntryMatcher>create(i -> i.group(
        LoggedOptionalField.strict("item", IdOrTag.codec(Registries.ITEM)).forGetter(EntryMatcher::item),
        LoggedOptionalField.strict("tag", IdCodecs.tagKey(Registries.ITEM)).forGetter(EntryMatcher::tag),
        LoggedOptionalField.strict("loot_table", IdCodecs.ID).forGetter(EntryMatcher::lootTable),
        LoggedOptionalField.strict("type", BuiltInRegistries.LOOT_POOL_ENTRY_TYPE.byNameCodec()).forGetter(EntryMatcher::type)
    ).apply(i, EntryMatcher::new)).flatXmap(EntryMatcher::validate, DataResult::success);

    private static DataResult<EntryMatcher> validate(EntryMatcher matcher) {
        if (matcher.item.isEmpty() && matcher.tag.isEmpty() && matcher.lootTable.isEmpty() && matcher.type.isEmpty()) {
            return DataResult.error(() -> "An entry matcher needs at least one of 'item', 'tag', 'loot_table' or 'type'.");
        }
        return DataResult.success(matcher);
    }

    public boolean matches(LootPoolEntryContainer entry) {
        LootPoolEntryContainer target = ModifiedLootEntry.unwrap(entry);
        if (this.type.isPresent() && target.getType() != this.type.get()) return false;
        if (this.item.isPresent()) {
            Holder<Item> held = LootStructure.item(target);
            if (held == null || !this.item.get().matches(held)) return false;
        }
        if (this.tag.isPresent() && !this.tag.get().equals(LootStructure.tag(target))) return false;
        return this.lootTable.isEmpty() || this.lootTable.get().equals(LootStructure.tableId(target));
    }

    public boolean matchesDeep(LootPoolEntryContainer entry) {
        if (this.matches(entry)) return true;
        List<LootPoolEntryContainer> children = LootStructure.children(ModifiedLootEntry.unwrap(entry));
        if (children == null) return false;
        for (int i = 0; i < children.size(); i++) {
            if (this.matchesDeep(children.get(i))) return true;
        }
        return false;
    }

    public boolean matchesPool(LootPool pool) {
        List<LootPoolEntryContainer> entries = LootStructure.entries(pool);
        for (int i = 0; i < entries.size(); i++) {
            if (this.matchesDeep(entries.get(i))) return true;
        }
        return false;
    }
}
