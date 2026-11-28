package dev.overgrown.apoli.compat.pointblank;

import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import dev.overgrown.apoli.compat.gun.GunConfigs.ReloadPhase;
import dev.overgrown.apoli.compat.gun.GunPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Who is reloading which gun. Point Blank reloads on the client; the server hears about it when the client reports the
// gun's state to show it to other players, and once for each time rounds are loaded.
public final class PointBlankReloads {
    private PointBlankReloads() {}

    private static final class Reload {
        final UUID gun;
        boolean loaded;

        Reload(UUID gun) {
            this.gun = gun;
        }
    }

    private static final Map<UUID, Reload> RELOADS = new ConcurrentHashMap<>();

    public static boolean isReloading(LivingEntity entity) {
        if (!(entity instanceof Player player) || !PointBlankGuns.isGun(player.getMainHandItem())) return false;
        if (player.level().isClientSide()) return PointBlankClient.isReloading(player);
        Reload reload = RELOADS.get(player.getUUID());
        return reload != null && reload.gun.equals(GunItem.getItemStackId(player.getMainHandItem()));
    }

    // The player's client reports that a gun is, or isn't, in its reload state.
    public static void onState(ServerPlayer player, UUID gun, boolean reloading) {
        ItemStack held = player.getMainHandItem();
        boolean holding = gun.equals(GunItem.getItemStackId(held));
        Reload reload = RELOADS.get(player.getUUID());
        if (reloading) {
            if (holding && (reload == null || !reload.gun.equals(gun)) && canReload(player, held)) start(player, held, gun);
        } else if (reload != null && reload.gun.equals(gun)) {
            RELOADS.remove(player.getUUID());
            // Without rounds loaded the reload was called off.
            if (reload.loaded && holding) GunPowers.onReload(player, held, PointBlankGuns.gunId(held), ReloadPhase.FINISH);
        }
    }

    // Rounds were loaded. Happens several times for guns loaded shell by shell.
    public static void onLoaded(ServerPlayer player, ItemStack stack) {
        UUID gun = GunItem.getItemStackId(stack);
        if (gun == null || !gun.equals(GunItem.getItemStackId(player.getMainHandItem()))) return;
        Reload reload = RELOADS.get(player.getUUID());
        if (reload == null || !reload.gun.equals(gun)) reload = start(player, stack, gun);
        reload.loaded = true;
    }

    private static Reload start(ServerPlayer player, ItemStack stack, UUID gun) {
        Reload reload = new Reload(gun);
        RELOADS.put(player.getUUID(), reload);
        GunPowers.onReload(player, stack, PointBlankGuns.gunId(stack), ReloadPhase.START);
        return reload;
    }

    private static boolean canReload(ServerPlayer player, ItemStack stack) {
        FireModeInstance mode = GunItem.getFireModeInstance(stack);
        return mode != null && stack.getItem() instanceof GunItem gun && gun.canReloadGun(stack, player, mode) > 0;
    }
}
