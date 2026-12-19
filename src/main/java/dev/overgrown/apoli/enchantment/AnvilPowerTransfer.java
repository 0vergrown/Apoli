package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.item.ItemPowers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class AnvilPowerTransfer {
    private AnvilPowerTransfer() {}

    public static int transfer(ItemStack from, ItemStack to) {
        ListTag incoming = ItemPowers.read(from);
        if (incoming == null) return 0;
        int[] moved = {0};
        CustomData.update(DataComponents.CUSTOM_DATA, to, tag -> {
            ListTag list = tag.getList(ItemPowers.POWERS, Tag.TAG_COMPOUND);
            for (Tag entry : incoming) {
                if (!(entry instanceof CompoundTag power) || contains(list, power)) continue;
                list.add(power.copy());
                moved[0]++;
            }
            if (moved[0] > 0) tag.put(ItemPowers.POWERS, list);
        });
        return moved[0];
    }

    private static boolean contains(ListTag list, CompoundTag power) {
        String id = power.getString(ItemPowers.ID);
        String slot = power.getString(ItemPowers.SLOT);
        for (Tag entry : list) {
            if (entry instanceof CompoundTag existing && id.equals(existing.getString(ItemPowers.ID))
                && slot.equals(existing.getString(ItemPowers.SLOT))) {
                return true;
            }
        }
        return false;
    }
}
