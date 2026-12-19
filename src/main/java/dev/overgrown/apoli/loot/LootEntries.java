package dev.overgrown.apoli.loot;

import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

public final class LootEntries {
    private LootEntries() {}

    @Nullable
    public static LootPoolEntryContainer remove(LootPoolEntryContainer entry, EntryMatcher matcher) {
        if (matcher.matches(entry)) return null;
        return children(entry, child -> remove(child, matcher));
    }

    public static LootPoolEntryContainer modify(LootPoolEntryContainer entry, EntryMatcher matcher,
                                                EntryModification modification, LootTable previous) {
        if (matcher.matches(entry)) return modification.apply(entry, previous);
        return children(entry, child -> modify(child, matcher, modification, previous));
    }

    public static LootPoolEntryContainer bind(LootPoolEntryContainer entry, LootTable previous) {
        if (LootStructure.isPlaceholder(entry)) return LootStructure.bound(entry, previous);
        return children(entry, child -> bind(child, previous));
    }

    public static boolean hasPlaceholder(LootPoolEntryContainer entry) {
        LootPoolEntryContainer target = ModifiedLootEntry.unwrap(entry);
        if (LootStructure.isPlaceholder(target)) return true;
        List<LootPoolEntryContainer> children = LootStructure.children(target);
        if (children == null) return false;
        for (int i = 0; i < children.size(); i++) {
            if (hasPlaceholder(children.get(i))) return true;
        }
        return false;
    }

    public static boolean hasPlaceholder(LootPool pool) {
        List<LootPoolEntryContainer> entries = LootStructure.entries(pool);
        for (int i = 0; i < entries.size(); i++) {
            if (hasPlaceholder(entries.get(i))) return true;
        }
        return false;
    }

    public static LootPool bind(LootPool pool, LootTable previous) {
        List<LootPoolEntryContainer> entries = LootStructure.entries(pool);
        List<LootPoolEntryContainer> bound = bind(entries, previous);
        if (bound == entries) return pool;
        return LootStructure.pool(LootStructure.rolls(pool), LootStructure.bonusRolls(pool), bound,
            LootStructure.conditions(pool), LootStructure.functions(pool));
    }

    public static List<LootPoolEntryContainer> bind(List<LootPoolEntryContainer> entries, LootTable previous) {
        List<LootPoolEntryContainer> out = null;
        for (int i = 0; i < entries.size(); i++) {
            LootPoolEntryContainer entry = entries.get(i);
            LootPoolEntryContainer bound = bind(entry, previous);
            if (bound != entry && out == null) out = new ArrayList<>(entries.subList(0, i));
            if (out != null) out.add(bound);
        }
        return out == null ? entries : out;
    }

    @Nullable
    private static LootPoolEntryContainer children(LootPoolEntryContainer entry,
                                                   UnaryOperator<LootPoolEntryContainer> edit) {
        if (entry instanceof ModifiedLootEntry modified) {
            LootPoolEntryContainer inner = edit.apply(modified.delegate());
            if (inner == null) return null;
            return inner == modified.delegate() ? entry : modified.withDelegate(inner);
        }
        List<LootPoolEntryContainer> children = LootStructure.children(entry);
        if (children == null) return entry;
        List<LootPoolEntryContainer> out = null;
        for (int i = 0; i < children.size(); i++) {
            LootPoolEntryContainer child = children.get(i);
            LootPoolEntryContainer edited = edit.apply(child);
            if (edited != child && out == null) out = new ArrayList<>(children.subList(0, i));
            if (out != null && edited != null) out.add(edited);
        }
        return out == null ? entry : LootStructure.composite(entry, out);
    }
}
