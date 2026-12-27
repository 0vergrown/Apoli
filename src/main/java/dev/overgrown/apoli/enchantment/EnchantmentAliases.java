package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.compat.forge.ForgeRegistryWrapper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class EnchantmentAliases {
    private static final Map<ResourceLocation, ResourceLocation> ALIASES = Map.of(
        new ResourceLocation("sweeping_edge"), new ResourceLocation("sweeping"));

    private EnchantmentAliases() {}

    public static void init() {
        if (BuiltInRegistries.ENCHANTMENT instanceof ForgeRegistryWrapper wrapper) ALIASES.forEach(wrapper::apoli$alias);
    }

    @Nullable
    public static ResourceLocation target(@Nullable ResourceLocation id) {
        return id == null ? null : ALIASES.get(id);
    }
}
