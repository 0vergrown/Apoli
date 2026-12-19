package dev.overgrown.apoli.mixin.loot;

import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(LootPoolSingletonContainer.class)
public interface LootPoolSingletonContainerAccessor {
    @Accessor("weight")
    int apoli$weight();

    @Accessor("quality")
    int apoli$quality();

    @Accessor("functions")
    List<LootItemFunction> apoli$functions();
}
