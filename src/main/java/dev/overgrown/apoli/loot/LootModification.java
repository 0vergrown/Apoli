package dev.overgrown.apoli.loot;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LootModification {
    private static final int CACHED = 4096;

    @Nullable
    private final ResourceLocation replace;
    private final List<LootPool> addPools;
    private final List<PoolModification> modifyPools;
    private final List<LootSelector> removePools;
    private final List<LootItemFunction> addFunctions;
    private final boolean placeholders;
    private final Map<LootTable, LootTable> built = new ConcurrentHashMap<>();

    public LootModification(@Nullable ResourceLocation replace, List<LootPool> addPools, List<PoolModification> modifyPools,
                            List<LootSelector> removePools, List<LootItemFunction> addFunctions) {
        this.replace = replace;
        this.addPools = addPools;
        this.modifyPools = modifyPools;
        this.removePools = removePools;
        this.addFunctions = addFunctions;
        this.placeholders = anyPlaceholder(addPools, modifyPools);
    }

    public static LootModification replacing(ResourceLocation table) {
        return new LootModification(table, List.of(), List.of(), List.of(), List.of());
    }

    private static boolean anyPlaceholder(List<LootPool> pools, List<PoolModification> modifications) {
        for (int i = 0; i < pools.size(); i++) {
            if (LootEntries.hasPlaceholder(pools.get(i))) return true;
        }
        for (int i = 0; i < modifications.size(); i++) {
            if (modifications.get(i).placeholders()) return true;
        }
        return false;
    }

    public boolean isEmpty() {
        return this.replace == null && this.addPools.isEmpty() && this.modifyPools.isEmpty()
            && this.removePools.isEmpty() && this.addFunctions.isEmpty();
    }

    public LootTable apply(LootTable input, ResourceLocation table, LootContext context) {
        LootTable cached = this.built.get(input);
        if (cached != null) return cached;
        LootTable result = this.build(input, table, context);
        if (this.built.size() >= CACHED) this.built.clear();
        LootTable raced = this.built.putIfAbsent(input, result);
        return raced != null ? raced : result;
    }

    private LootTable build(LootTable input, ResourceLocation table, LootContext context) {
        LootTable previous = LootStructure.rollable(input);
        LootTable base = input;
        boolean replaced = false;
        if (this.replace != null) {
            LootTable replacement = LootStructure.lookup(context, this.replace);
            if (replacement == null) {
                LootWarnings.missingTable(this.replace);
            } else {
                base = replacement;
                replaced = true;
            }
        }
        List<LootPool> basePools = LootStructure.pools(base);
        List<LootItemFunction> baseFunctions = LootStructure.functions(base);
        boolean changed = replaced;
        if (replaced) {
            List<LootPool> bound = new ArrayList<>(basePools.size());
            for (int i = 0; i < basePools.size(); i++) bound.add(LootEntries.bind(basePools.get(i), previous));
            basePools = bound;
        }
        boolean[] removed = this.removed(basePools, table);
        List<LootPool> pools = new ArrayList<>(basePools.size() + this.addPools.size());
        for (int i = 0; i < basePools.size(); i++) {
            if (removed[i]) {
                changed = true;
                continue;
            }
            LootPool basePool = basePools.get(i);
            LootPool pool = basePool;
            for (int m = 0; m < this.modifyPools.size(); m++) {
                PoolModification modification = this.modifyPools.get(m);
                if (modification.selects(i, basePool)) pool = modification.apply(pool, previous, table, i);
            }
            if (pool != basePool) changed = true;
            pools.add(pool);
        }
        this.warnMissingPools(basePools.size(), table);
        for (int i = 0; i < this.addPools.size(); i++) {
            LootPool pool = this.addPools.get(i);
            pools.add(this.placeholders ? LootEntries.bind(pool, previous) : pool);
            changed = true;
        }
        if (!this.addFunctions.isEmpty()) changed = true;
        if (!changed) return input;
        if (replaced && pools.equals(LootStructure.pools(base)) && this.addFunctions.isEmpty()) {
            return LootStructure.rollable(base);
        }
        return LootStructure.table(base, pools, LootStructure.concat(baseFunctions, this.addFunctions));
    }

    private boolean[] removed(List<LootPool> pools, ResourceLocation table) {
        boolean[] removed = new boolean[pools.size()];
        for (int s = 0; s < this.removePools.size(); s++) {
            LootSelector selector = this.removePools.get(s);
            if (selector.isIndex()) {
                if (selector.index() < removed.length) removed[selector.index()] = true;
                continue;
            }
            for (int i = 0; i < removed.length; i++) {
                if (!removed[i] && selector.matcher().matchesPool(pools.get(i))) removed[i] = true;
            }
        }
        return removed;
    }

    private void warnMissingPools(int size, ResourceLocation table) {
        for (int i = 0; i < this.removePools.size(); i++) {
            LootSelector selector = this.removePools.get(i);
            if (selector.isIndex() && selector.index() >= size) LootWarnings.missingPool(table, selector.index(), size);
        }
        for (int i = 0; i < this.modifyPools.size(); i++) {
            LootSelector selector = this.modifyPools.get(i).pool();
            if (selector.isIndex() && selector.index() >= size) LootWarnings.missingPool(table, selector.index(), size);
        }
    }
}
