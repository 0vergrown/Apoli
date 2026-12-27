package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.compat.backpack.mixin.AnotherPlayerAccessor;
import io.github.fabricators_of_create.porting_lib.transfer.item.ItemStackHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackSettingsContainerMenu;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedcore.common.gui.SophisticatedMenuProvider;
import net.p3pp3rf1y.sophisticatedcore.extensions.entity.SophisticatedPlayer;
import net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents;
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
        return BackpackWrapper.fromStack(stack);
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

    static boolean hasContents(ItemStack stack) {
        return stack.has(ModCoreDataComponents.STORAGE_UUID.get());
    }

    static boolean same(ItemStack a, ItemStack b) {
        if (a == b) return true;
        UUID contents = a.get(ModCoreDataComponents.STORAGE_UUID.get());
        return contents != null && contents.equals(b.get(ModCoreDataComponents.STORAGE_UUID.get()));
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
        return inventory.isItemValid(slot, stack) && stack.getCount() <= inventory.getStackLimit(slot, stack);
    }

    static ItemStack insert(InventoryHandler inventory, int slot, ItemStack stack) {
        ItemStack rest = stack;
        if (slot >= 0 && slot < size(inventory)) rest = inventory.insertItemOnlyToSlot(slot, rest, false);
        return rest.isEmpty() ? ItemStack.EMPTY : inventory.insertItem(rest, false);
    }

    static double measureFill(ItemStack stack) {
        InventoryHandler inventory = wrapper(stack).getInventoryHandler();
        int slots = size(inventory);
        if (slots == 0) return 0;
        double total = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack held = inventory.getStackInSlot(slot);
            if (held.isEmpty()) continue;
            int limit = Math.max(1, inventory.getStackLimit(slot, held));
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
        wrapper(stack).setColors(main | 0xFF000000, accent | 0xFF000000);
    }

    static int tierSlots(Item item) {
        return item instanceof BackpackItem backpack ? backpack.getNumberOfSlots() : 0;
    }

    static int tierUpgradeSlots(Item item) {
        return item instanceof BackpackItem backpack ? backpack.getNumberOfUpgradeSlots() : 0;
    }

    static int storedSlots(ItemStack stack) {
        Integer slots = stack.get(ModCoreDataComponents.NUMBER_OF_INVENTORY_SLOTS.get());
        return slots == null ? -1 : slots;
    }

    static int storedUpgradeSlots(ItemStack stack) {
        Integer slots = stack.get(ModCoreDataComponents.NUMBER_OF_UPGRADE_SLOTS.get());
        return slots == null ? -1 : slots;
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
