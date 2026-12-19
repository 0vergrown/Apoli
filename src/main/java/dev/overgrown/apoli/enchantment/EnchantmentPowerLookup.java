package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.data.EquipmentSlot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class EnchantmentPowerLookup {
    private EnchantmentPowerLookup() {}

    public static Set<ResourceLocation> powerIdsForSlot(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty() || !EnchantmentEngine.active()) return Set.of();
        ListTag enchantments = stack.getEnchantmentTags();
        if (enchantments.isEmpty()) return Set.of();
        Set<ResourceLocation> out = null;
        for (int i = 0; i < enchantments.size(); i++) {
            CompoundTag entry = enchantments.getCompound(i);
            int level = Mth.clamp(entry.getInt("lvl"), 0, 255);
            if (level <= 0) continue;
            EnchantmentData data = EnchantmentData.of(EnchantmentEngine.enchantment(entry.getString("id")));
            if (data == null) continue;
            EnchantmentPowers powers = data.effects().get(EnchantmentEffectComponents.POWERS);
            if (powers == null || !data.matchingSlot(slot.vanilla())) continue;
            List<ResourceLocation> ids = powers.at(level);
            if (ids.isEmpty()) continue;
            if (out == null) out = new LinkedHashSet<>();
            out.addAll(ids);
        }
        return out == null ? Set.of() : out;
    }
}
