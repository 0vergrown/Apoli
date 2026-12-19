package dev.overgrown.apoli.enchantment;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

public interface RuntimeEnchantmentRegistry {
    void apoli$unregisterData(Set<ResourceLocation> keep);
    DataEnchantment apoli$registerData(DataEnchantment enchantment);
    boolean apoli$placeDataAt(DataEnchantment enchantment, int id);
}
