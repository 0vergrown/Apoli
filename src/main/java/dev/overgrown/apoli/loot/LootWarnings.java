package dev.overgrown.apoli.loot;

import dev.overgrown.apoli.Apoli;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class LootWarnings {
    private static final int KEPT = 512;
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private LootWarnings() {}

    public static void missingTable(ResourceLocation table) {
        if (first("table|" + table)) {
            Apoli.LOGGER.warn("[Apoli] apoli:modify_loot_table points at loot table \"{}\", which does not exist; it is skipped.", table);
        }
    }

    public static void missingPool(ResourceLocation table, int index, int size) {
        if (first("pool|" + table + '|' + index)) {
            Apoli.LOGGER.warn("[Apoli] apoli:modify_loot_table points at pool {} of loot table \"{}\", which has {} pool(s); "
                + "pools count from 0, so this part is skipped.", index, table, size);
        }
    }

    public static void missingEntry(ResourceLocation table, int pool, int index, int size) {
        if (first("entry|" + table + '|' + pool + '|' + index)) {
            Apoli.LOGGER.warn("[Apoli] apoli:modify_loot_table points at entry {} of pool {} in loot table \"{}\", which has {} "
                + "entries; entries count from 0, so this part is skipped.", index, pool, table, size);
        }
    }

    public static void badReplacement(String pattern, ResourceLocation table, String reason) {
        if (first("replace|" + pattern + '|' + table)) {
            Apoli.LOGGER.warn("[Apoli] apoli:modify_loot_table could not build a replacement for loot table \"{}\" from the "
                + "pattern \"{}\": {}. It is skipped.", table, pattern, reason);
        }
    }

    private static boolean first(String key) {
        if (SEEN.size() >= KEPT) return false;
        return SEEN.add(key);
    }
}
