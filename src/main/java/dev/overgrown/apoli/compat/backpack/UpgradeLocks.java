package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerTypeUsage;
import dev.overgrown.apoli.power.builtin.PreventBackpackUpgradePower;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

final class UpgradeLocks {
    private static final int INTERVAL = 10;
    private static final int HOLD = 25;
    private static final int MOST_SLOTS = Long.SIZE;

    private static final PowerTypeUsage.Handle USAGE = PowerTypeUsage.handle(PreventBackpackUpgradePower.CANONICAL);
    private static final List<LockableUpgrades> LOCKED = new ArrayList<>();

    private UpgradeLocks() {}

    static void tick(MinecraftServer server, int now) {
        if (now % INTERVAL == 0 && USAGE.isHeld()) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (PowerLookup.holdsType(player, PreventBackpackUpgradePower.CANONICAL)) refresh(player, now + HOLD);
            }
        }
        sweep(now);
    }

    private static void refresh(ServerPlayer player, int until) {
        SophisticatedAccess.forEach(player, backpack -> refresh(player, backpack, until));
    }

    private static void refresh(ServerPlayer player, ItemStack backpack, int until) {
        if (!SophisticatedAccess.hasContents(backpack)) return;
        long slots = 0L;
        List<ItemStack> upgrades = SophisticatedAccess.upgradeItems(backpack);
        for (int slot = 0; slot < upgrades.size() && slot < MOST_SLOTS; slot++) {
            ItemStack upgrade = upgrades.get(slot);
            if (!upgrade.isEmpty() && PreventBackpackUpgradePower.stopsWorking(player, backpack, upgrade)) slots |= 1L << slot;
        }
        LockableUpgrades lockable = SophisticatedAccess.lockable(backpack);
        if (lockable == null || slots == 0L && lockable.apoli$lockedSlots() == 0L) return;
        if (slots != 0L && lockable.apoli$lockedSlots() == 0L) LOCKED.add(lockable);
        lockable.apoli$lock(slots, until);
    }

    private static void sweep(int now) {
        if (LOCKED.isEmpty()) return;
        for (int i = LOCKED.size() - 1; i >= 0; i--) {
            LockableUpgrades lockable = LOCKED.get(i);
            if (lockable.apoli$lockedSlots() != 0L && lockable.apoli$lockedUntil() - now > 0) continue;
            LOCKED.remove(i);
            lockable.apoli$lock(0L, now);
        }
    }

    static void clear() {
        LOCKED.clear();
    }
}
