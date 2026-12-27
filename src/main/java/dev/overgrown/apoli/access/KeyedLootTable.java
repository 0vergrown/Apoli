package dev.overgrown.apoli.access;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

public interface KeyedLootTable {
    @Nullable
    ResourceLocation apoli$key();

    void apoli$setKey(ResourceLocation key);

    LootTable apoli$unkeyed();

    static Object keyed(Object element, ResourceLocation id) {
        if (element instanceof LootTable table && table != LootTable.EMPTY) {
            KeyedLootTable keyed = (KeyedLootTable) table;
            if (keyed.apoli$key() == null) keyed.apoli$setKey(id);
        }
        return element;
    }
}
