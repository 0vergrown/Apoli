package dev.overgrown.apoli.compat.backpack;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public interface BackpackView extends Container {

    boolean fits(int slot, ItemStack stack);

    ItemStack insert(int slot, ItemStack stack);

    void commit();
}
