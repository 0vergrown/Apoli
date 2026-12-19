package dev.overgrown.apoli.enchantment;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface ArrowWeaponAccess {
    @Nullable
    ItemStack apoli$weapon();

    void apoli$setWeapon(@Nullable ItemStack weapon);
}
