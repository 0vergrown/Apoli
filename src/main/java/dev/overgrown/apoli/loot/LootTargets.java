package dev.overgrown.apoli.loot;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LootTargets {
    private static final int CACHED = 8192;
    private static final Plan NONE = new Plan(null, null);

    private final List<LootTablePattern> patterns;
    private final List<LegacyReplacement> legacy;
    @Nullable
    private final LootModification modification;
    private final Map<ResourceLocation, Plan> plans = new ConcurrentHashMap<>();
    private final Map<ResourceLocation, LootModification> replacements = new ConcurrentHashMap<>();

    public LootTargets(List<LootTablePattern> patterns, List<LegacyReplacement> legacy, @Nullable LootModification modification) {
        this.patterns = patterns;
        this.legacy = legacy;
        this.modification = modification == null || modification.isEmpty() ? null : modification;
    }

    public Plan planFor(ResourceLocation table) {
        Plan plan = this.plans.get(table);
        if (plan != null) return plan;
        plan = this.plan(table);
        if (this.plans.size() < CACHED) this.plans.put(table, plan);
        return plan;
    }

    private Plan plan(ResourceLocation table) {
        String id = table.toString();
        LootModification replacement = null;
        for (int i = 0; i < this.legacy.size(); i++) {
            LegacyReplacement candidate = this.legacy.get(i);
            if (!candidate.matches(id)) continue;
            ResourceLocation target = candidate.resolve(id, table);
            if (target == null) continue;
            replacement = this.replacements.computeIfAbsent(target, LootModification::replacing);
            break;
        }
        LootModification flat = null;
        if (this.modification != null) {
            for (int i = 0; i < this.patterns.size(); i++) {
                if (this.patterns.get(i).matches(id)) {
                    flat = this.modification;
                    break;
                }
            }
        }
        return replacement == null && flat == null ? NONE : new Plan(replacement, flat);
    }

    public record Plan(@Nullable LootModification legacy, @Nullable LootModification modification) {
        public boolean isEmpty() {
            return this.legacy == null && this.modification == null;
        }

        public LootTable apply(LootTable input, ResourceLocation table, LootContext context) {
            LootTable current = input;
            if (this.legacy != null) current = this.legacy.apply(current, table, context);
            if (this.modification != null) current = this.modification.apply(current, table, context);
            return current;
        }
    }
}
