package dev.overgrown.apoli.compat.forge;

import net.minecraft.resources.ResourceLocation;

public interface ForgeRegistryWrapper {
    void apoli$attach(ForgeRegistryTable table);

    void apoli$alias(ResourceLocation alias, ResourceLocation target);
}
