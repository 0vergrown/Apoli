package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.power.builtin.PreventBackpackPower;
import dev.overgrown.apoli.power.builtin.PreventBackpackUpgradePower;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BackpackMenus {
    public record Shown(ItemStack backpack, @Nullable Player owner) {
        static final Shown NOTHING = new Shown(ItemStack.EMPTY, null);
    }

    public record Change(Shown closed, Shown opened) {}

    private static final class Watch {
        private int tick;
        private Shown shown = Shown.NOTHING;
        private @Nullable Change change;
    }

    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private BackpackMenus() {}

    public static Shown shownTo(ServerPlayer player) {
        ItemStack backpack = SophisticatedAccess.inMenu(player.containerMenu);
        return backpack.isEmpty() ? Shown.NOTHING : new Shown(backpack, SophisticatedAccess.owner(player.containerMenu));
    }

    public static @Nullable Change change(ServerPlayer player) {
        int now = player.server.getTickCount();
        Watch watch = WATCHES.get(player.getUUID());
        if (watch == null) {
            watch = new Watch();
            watch.tick = now - 2;
            WATCHES.put(player.getUUID(), watch);
        }
        if (watch.tick == now) return watch.change;
        ItemStack backpack = SophisticatedAccess.inMenu(player.containerMenu);
        boolean watching = watch.tick == now - 1;
        watch.tick = now;
        watch.change = null;
        if (SophisticatedAccess.same(backpack, watch.shown.backpack())) return null;
        Shown shown = shownTo(player);
        if (watching) watch.change = new Change(watch.shown, shown);
        watch.shown = shown;
        return watch.change;
    }

    static void forget(UUID player) {
        WATCHES.remove(player);
    }

    static void clear() {
        WATCHES.clear();
    }

    public static @Nullable AbstractContainerMenu allow(ServerPlayer player, @Nullable AbstractContainerMenu menu,
                                                        boolean screenOpen) {
        ItemStack backpack = SophisticatedAccess.inMenu(menu);
        if (backpack.isEmpty()) return menu;
        Player owner = SophisticatedAccess.owner(menu);
        if (!PreventBackpackPower.stops(player, backpack, owner)) return menu;
        menu.removed(player);
        if (screenOpen) player.connection.send(new ClientboundContainerClosePacket(menu.containerId));
        PreventBackpackPower.onStopped(player, backpack, owner);
        return null;
    }

    public static boolean mayInstall(AbstractContainerMenu menu, Player player, int slot, ItemStack upgrade) {
        ItemStack backpack = SophisticatedAccess.inMenu(menu);
        if (backpack.isEmpty()) return true;
        return slot >= OwnBackpacks.builtIn(backpack).size()
            && !PreventBackpackUpgradePower.stopsInstalling(player, backpack, upgrade);
    }

    public static boolean mayTakeOut(AbstractContainerMenu menu, int slot) {
        ItemStack backpack = SophisticatedAccess.inMenu(menu);
        return backpack.isEmpty() || slot >= OwnBackpacks.builtIn(backpack).size();
    }
}
