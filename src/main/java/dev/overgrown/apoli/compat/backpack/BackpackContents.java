package dev.overgrown.apoli.compat.backpack;

import io.github.fabricators_of_create.porting_lib.transfer.item.ItemStackHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;

final class BackpackContents implements BackpackView {
    private final ItemStackHandler handler;
    private final int size;
    private final ItemStack[] handed;
    private final ItemStack[] before;

    BackpackContents(ItemStackHandler handler, boolean edit) {
        this.handler = handler;
        this.size = SophisticatedAccess.size(handler);
        this.handed = edit ? new ItemStack[size] : null;
        this.before = edit ? new ItemStack[size] : null;
    }

    @Override
    public int getContainerSize() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        for (int slot = 0; slot < size; slot++) {
            if (!getItem(slot).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot < 0 || slot >= size) return ItemStack.EMPTY;
        if (handed == null) return handler.getStackInSlot(slot);
        ItemStack known = handed[slot];
        if (known != null) return known;
        ItemStack stack = handler.getStackInSlot(slot);
        remember(slot, stack);
        return stack;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack held = getItem(slot);
        if (held.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack rest = held.copy();
        ItemStack taken = rest.split(amount);
        setItem(slot, rest.isEmpty() ? ItemStack.EMPTY : rest);
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack held = getItem(slot);
        if (!held.isEmpty()) setItem(slot, ItemStack.EMPTY);
        return held;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= size || !fits(slot, stack)) return;
        handler.setStackInSlot(slot, stack);
        if (handed != null) remember(slot, stack);
    }

    private void remember(int slot, ItemStack stack) {
        handed[slot] = stack;
        before[slot] = stack.copy();
    }

    @Override
    public boolean fits(int slot, ItemStack stack) {
        return stack.isEmpty() || !(handler instanceof InventoryHandler inventory)
            || SophisticatedAccess.accepts(inventory, slot, stack);
    }

    @Override
    public ItemStack insert(int slot, ItemStack stack) {
        commit();
        if (!(handler instanceof InventoryHandler inventory)) return stack;
        ItemStack rest = SophisticatedAccess.insert(inventory, slot, stack);
        if (handed != null) {
            java.util.Arrays.fill(handed, null);
            java.util.Arrays.fill(before, null);
        }
        return rest;
    }

    @Override
    public void commit() {
        if (handed == null) return;
        for (int slot = 0; slot < size; slot++) {
            ItemStack now = handed[slot];
            if (now == null || ItemStack.matches(now, before[slot])) continue;
            handler.setStackInSlot(slot, now.isEmpty() ? ItemStack.EMPTY : now);
            before[slot] = now.copy();
        }
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < size; slot++) setItem(slot, ItemStack.EMPTY);
    }

    @Override
    public void setChanged() {}

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
