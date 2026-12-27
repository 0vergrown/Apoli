package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.access.KeyedLootTable;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LootDataManager.class)
public abstract class LootDataManagerMixin {
    @ModifyReturnValue(method = "m_278667_", at = @At("RETURN"), remap = false)
    private Object apoli$keyLootTable(Object element, @Local(argsOnly = true) LootDataId<?> id) {
        return KeyedLootTable.keyed(element, id.location());
    }
}
