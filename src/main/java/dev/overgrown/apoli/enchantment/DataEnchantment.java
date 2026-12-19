package dev.overgrown.apoli.enchantment;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

public final class DataEnchantment extends Enchantment {
    public final ResourceLocation id;

    public DataEnchantment(ResourceLocation id) {
        super(Rarity.COMMON, EnchantmentCategory.VANISHABLE, new EquipmentSlot[0]);
        this.id = id;
    }

    public static Rarity rarityFor(int weight) {
        if (weight >= 10) return Rarity.COMMON;
        if (weight >= 5) return Rarity.UNCOMMON;
        if (weight >= 2) return Rarity.RARE;
        return Rarity.VERY_RARE;
    }
}
