package dev.overgrown.apoli.compat.forge;

import net.minecraft.resources.ResourceLocation;

import java.util.function.Predicate;

public interface ForgeRegistryTable {
    void apoli$add(ResourceLocation id, Object value);

    void apoli$retire(Predicate<Object> retires);

    int apoli$idOf(Object value);

    boolean apoli$moveTo(Object value, int id);

    void apoli$alias(ResourceLocation alias, ResourceLocation target);
}
