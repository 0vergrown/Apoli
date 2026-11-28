package dev.overgrown.apoli.compat.pointblank;

import com.vicmatskiv.pointblank.client.GunClientState;
import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import dev.overgrown.apoli.compat.pointblank.mixin.GunClientStateAccessor;
import dev.overgrown.apoli.network.payload.GunAmmoS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class PointBlankClient {
    private PointBlankClient() {}

    public static boolean isReloading(Player player) {
        GunClientState state = GunClientState.getMainHeldState(player);
        return state != null && state.isReloading();
    }

    // Adds to the gun's own count on the client, and puts off its next check of the item, which may be older.
    public static void onAmmo(GunAmmoS2C payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        ItemStack held = player.getMainHandItem();
        FireModeInstance mode = GunItem.getFireModeInstance(held);
        if (mode == null || !(held.getItem() instanceof GunItem gun) || !payload.gun().equals(GunItem.getItemStackId(held))) return;
        // Looked up by slot: in singleplayer the server has a state under the same ID.
        GunClientState state = GunClientState.getState(player, held, player.getInventory().selected, false);
        if (state == null) return;
        GunClientStateAccessor accessor = (GunClientStateAccessor) state;
        int rounds = accessor.apoli$ammoCount().getAmmoCount(mode) + payload.added();
        accessor.apoli$ammoCount().setAmmoCount(mode, Math.min(rounds, gun.getMaxAmmoCapacity(held, mode)));
        accessor.apoli$setLastSyncTime(player.level().getGameTime());
    }
}
