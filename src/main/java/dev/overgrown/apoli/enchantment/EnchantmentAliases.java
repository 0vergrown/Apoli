package dev.overgrown.apoli.enchantment;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class EnchantmentAliases {
    private static final Map<ResourceLocation, ResourceLocation> ALIASES = Map.of(
        new ResourceLocation("sweeping_edge"), new ResourceLocation("sweeping"));

    private EnchantmentAliases() {}

    @Nullable
    public static ResourceLocation target(@Nullable ResourceLocation id) {
        return id == null ? null : ALIASES.get(id);
    }
}
