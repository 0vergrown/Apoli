package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.data.EquipmentSlot;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class EnchantmentPowerLookup {
    private EnchantmentPowerLookup() {}

    public static Set<ResourceLocation> powerIdsForSlot(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty() || ApoliEnchantmentEffects.POWERS == null) return Set.of();
        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) return Set.of();
        Set<ResourceLocation> out = null;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            Enchantment enchantment = entry.getKey().value();
            EnchantmentPowers powers = enchantment.effects().get(ApoliEnchantmentEffects.POWERS);
            if (powers == null || !enchantment.matchingSlot(slot.vanilla())) continue;
            List<ResourceLocation> ids = powers.at(entry.getIntValue());
            if (ids.isEmpty()) continue;
            if (out == null) out = new LinkedHashSet<>();
            out.addAll(ids);
        }
        return out == null ? Set.of() : out;
    }
}
