package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.item.ItemPowers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class AnvilPowerTransfer {
    private AnvilPowerTransfer() {}

    public static boolean isPowerBook(ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK) && ItemPowers.read(stack) != null;
    }

    public static int transfer(ItemStack from, ItemStack to) {
        ListTag incoming = ItemPowers.read(from);
        if (incoming == null) return 0;
        CompoundTag existing = to.getTag();
        ListTag list = existing != null ? existing.getList(ItemPowers.POWERS, Tag.TAG_COMPOUND) : new ListTag();
        int moved = 0;
        for (Tag entry : incoming) {
            if (!(entry instanceof CompoundTag power) || contains(list, power)) continue;
            list.add(power.copy());
            moved++;
        }
        if (moved > 0) to.getOrCreateTag().put(ItemPowers.POWERS, list);
        return moved;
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
