package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.compat.backpack.mixin.AnotherPlayerAccessor;
import io.github.fabricators_of_create.porting_lib.transfer.item.ItemStackHandler;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.BackpackWrapperLookup;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackSettingsContainerMenu;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SophisticatedMenuProvider;
import net.p3pp3rf1y.sophisticatedcore.extensions.entity.SophisticatedPlayer;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class SophisticatedAccess {
    private static final String CARRIED = "apoli";
    private static final String WORN = "apoli_worn";
    private static final String CONTENTS = "contentsUuid";
    private static final String SLOTS = "inventorySlots";
    private static final String UPGRADE_SLOTS = "upgradeSlots";

    private SophisticatedAccess() {}

    static void register() {
        PlayerInventoryProvider provider = PlayerInventoryProvider.get();
        provider.addPlayerInventoryHandler(CARRIED, (player, time) -> Backpacks.names(player, false),
            (player, name) -> 1, (player, name, slot) -> Backpacks.own(player, name), false, false, false, false);
        provider.addPlayerInventoryHandler(WORN, (player, time) -> Backpacks.names(player, true),
            (player, name) -> 1, (player, name, slot) -> Backpacks.own(player, name), false, true, false, true);
    }

    static boolean isBackpack(ItemStack stack) {
        return stack.getItem() instanceof BackpackItem;
    }

    private static IBackpackWrapper wrapper(ItemStack stack) {
        return BackpackWrapperLookup.get(stack).orElse(IBackpackWrapper.Noop.INSTANCE);
    }

    static boolean any(Player player, boolean wornOnly, Predicate<ItemStack> wanted) {
        boolean[] found = {false};
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, handler, name, slot) -> {
            found[0] = wanted.test(backpack);
            return found[0];
        }, wornOnly);
        return found[0];
    }

    static ItemStack find(Player player, boolean wornOnly) {
        ItemStack[] found = {ItemStack.EMPTY};
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, handler, name, slot) -> {
            found[0] = backpack;
            return true;
        }, wornOnly);
        return found[0];
    }

    static void forEach(Player player, Consumer<ItemStack> consumer) {
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, handler, name, slot) -> {
            consumer.accept(backpack);
            return false;
        });
    }

    private static @Nullable UUID contentsId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(CONTENTS) ? tag.getUUID(CONTENTS) : null;
    }

    static boolean hasContents(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(CONTENTS);
    }

    static boolean same(ItemStack a, ItemStack b) {
        if (a == b) return true;
        UUID contents = contentsId(a);
        return contents != null && contents.equals(contentsId(b));
    }

    static void setContents(ItemStack stack, UUID contents) {
        IBackpackWrapper wrapper = wrapper(stack);
        wrapper.setContentsUuid(contents);
        wrapper.onContentsNbtUpdated();
    }

    static void deleteContents(ItemStack stack) {
        IBackpackWrapper wrapper = wrapper(stack);
        wrapper.removeContentsUuid();
        wrapper.onContentsNbtUpdated();
    }

    static BackpackView contents(ItemStack stack, boolean edit) {
        return new BackpackContents(wrapper(stack).getInventoryHandler(), edit);
    }

    static BackpackView upgrades(ItemStack stack) {
        return new BackpackContents(wrapper(stack).getUpgradeHandler(), true);
    }

    static List<ItemStack> upgradeItems(ItemStack stack) {
        return wrapper(stack).getRenderInfo().getUpgradeItems();
    }

    static @Nullable TrackedInventory tracked(ItemStack stack) {
        return wrapper(stack).getInventoryHandler() instanceof TrackedInventory tracked ? tracked : null;
    }

    static @Nullable LockableUpgrades lockable(ItemStack stack) {
        UpgradeHandler upgrades = wrapper(stack).getUpgradeHandler();
        return upgrades instanceof LockableUpgrades lockable ? lockable : null;
    }

    static int size(ItemStackHandler handler) {
        return handler.getSlotCount();
    }

    static boolean accepts(InventoryHandler inventory, int slot, ItemStack stack) {
        ItemVariant variant = ItemVariant.of(stack);
        return inventory.isItemValid(slot, variant, stack.getCount())
            && stack.getCount() <= inventory.getStackLimit(slot, variant);
    }

    static ItemStack insert(InventoryHandler inventory, int slot, ItemStack stack) {
        ItemVariant variant = ItemVariant.of(stack);
        long left = stack.getCount();
        try (Transaction transaction = Transaction.openNested(Transaction.getCurrentUnsafe())) {
            if (slot >= 0 && slot < size(inventory)) {
                left -= inventory.insertItemOnlyToSlot(slot, variant, left, transaction);
            }
            if (left > 0) left -= inventory.insert(variant, left, transaction);
            transaction.commit();
        }
        return left <= 0 ? ItemStack.EMPTY : stack.copyWithCount((int) left);
    }

    static double measureFill(ItemStack stack) {
        InventoryHandler inventory = wrapper(stack).getInventoryHandler();
        int slots = size(inventory);
        if (slots == 0) return 0;
        double total = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack held = inventory.getStackInSlot(slot);
            if (held.isEmpty()) continue;
            int limit = Math.max(1, inventory.getStackLimit(slot, ItemVariant.of(held)));
            total += Math.min(1.0, held.getCount() / (double) limit);
        }
        return total / slots;
    }

    static int mainColor(ItemStack stack) {
        return wrapper(stack).getMainColor();
    }

    static int accentColor(ItemStack stack) {
        return wrapper(stack).getAccentColor();
    }

    static void setColors(ItemStack stack, int main, int accent) {
        wrapper(stack).setColors(main & 0xFFFFFF, accent & 0xFFFFFF);
    }

    static int tierSlots(Item item) {
        return item instanceof BackpackItem backpack ? backpack.getNumberOfSlots() : 0;
    }

    static int tierUpgradeSlots(Item item) {
        return item instanceof BackpackItem backpack ? backpack.getNumberOfUpgradeSlots() : 0;
    }

    private static int stored(ItemStack stack, String key) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : -1;
    }

    static int storedSlots(ItemStack stack) {
        return stored(stack, SLOTS);
    }

    static int storedUpgradeSlots(ItemStack stack) {
        return stored(stack, UPGRADE_SLOTS);
    }

    static int columnsTaken(ItemStack upgrade) {
        return upgrade.getItem() instanceof IUpgradeItem<?> item ? item.getInventoryColumnsTaken() : 0;
    }

    static int resize(ItemStack stack, int slots, int upgradeSlots, int columns) {
        IBackpackWrapper wrapper = wrapper(stack);
        wrapper.setSlotNumbers(slots, upgradeSlots);
        wrapper.setColumnsTaken(columns, false);
        return slots - wrapper.getNumberOfSlotRows() * columns;
    }

    static void reload(ItemStack stack) {
        wrapper(stack).onContentsNbtUpdated();
    }

    static ItemStack inMenu(@Nullable AbstractContainerMenu menu) {
        if (menu instanceof BackpackContainer open) return open.getStorageWrapper().getBackpack();
        if (menu instanceof BackpackSettingsContainerMenu settings) return settings.getStorageWrapper().getBackpack();
        return ItemStack.EMPTY;
    }

    static @Nullable Player owner(@Nullable AbstractContainerMenu menu) {
        BackpackContext context = menu instanceof BackpackContainer open ? open.getBackpackContext()
            : menu instanceof BackpackSettingsContainerMenu settings ? settings.getBackpackContext() : null;
        return context instanceof BackpackContext.AnotherPlayer && context instanceof AnotherPlayerAccessor other
            ? other.apoli$otherPlayer() : null;
    }

    static void openOwn(ServerPlayer player, String name, boolean worn, Component title) {
        open(player, new BackpackContext.Item(worn ? WORN : CARRIED, name, 0), title);
    }

    static void openFirst(ServerPlayer player) {
        PlayerInventoryProvider.get().runOnBackpacks(player, (backpack, handler, name, slot) -> {
            open(player, new BackpackContext.Item(handler, name, slot), backpack.getHoverName());
            return true;
        });
    }

    private static void open(ServerPlayer player, BackpackContext context, Component title) {
        ((SophisticatedPlayer) player).sophisticatedCore_openMenu(new SophisticatedMenuProvider(
            (id, inventory, opener) -> new BackpackContainer(id, opener, context), title, false), context::toBuffer);
    }
}
