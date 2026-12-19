package dev.overgrown.apoli.enchantment;

import org.jetbrains.annotations.Nullable;

public interface EnchantmentDataAccess {
    @Nullable
    EnchantmentData apoli$data();

    void apoli$setData(@Nullable EnchantmentData data);
}
