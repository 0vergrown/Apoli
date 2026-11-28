package dev.overgrown.apoli.compat.pointblank.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import dev.overgrown.apoli.compat.gun.GunConfigs;
import dev.overgrown.apoli.compat.gun.GunPowers;
import dev.overgrown.apoli.compat.pointblank.PointBlankGuns;
import dev.overgrown.apoli.compat.pointblank.PointBlankReloads;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(GunItem.class)
public abstract class GunItemMixin {

    @ModifyReturnValue(method = "adjustInaccuracy", at = @At("RETURN"))
    private double apoli$modifyInaccuracy(double inaccuracy, Player player, ItemStack itemStack, boolean isAiming) {
        return GunPowers.modifyGun(player, PointBlankGuns.gunId(itemStack),
            isAiming ? GunConfigs.ModifyGun::aimInaccuracy : GunConfigs.ModifyGun::inaccuracy, inaccuracy);
    }

    @ModifyExpressionValue(method = "handleClientHitScanFireRequest", at = @At(value = "INVOKE",
        target = "Lcom/vicmatskiv/pointblank/item/GunItem;getMaxServerShootingDistance(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/server/level/ServerLevel;)D"))
    private double apoli$modifyRange(double distance, @Local(argsOnly = true) ServerPlayer player) {
        return GunPowers.modifyGun(player, PointBlankGuns.hurtingGun((GunItem) (Object) this, null), GunConfigs.ModifyGun::effectiveRange, distance);
    }

    @WrapWithCondition(method = {"handleClientHitScanFireRequest", "handleClientProjectileFireRequest"}, at = @At(value = "INVOKE",
        target = "Lcom/vicmatskiv/pointblank/item/GunItem;setAmmo(Lnet/minecraft/world/item/ItemStack;Lcom/vicmatskiv/pointblank/item/FireModeInstance;I)V"))
    private boolean apoli$saveAmmo(ItemStack itemStack, FireModeInstance mode, int ammo, @Local(argsOnly = true) ServerPlayer player) {
        if (!GunPowers.savesAmmo(player, PointBlankGuns.gunId(itemStack))) return true;
        PointBlankGuns.roundsAdded(player, itemStack, 1);
        return false;
    }

    @Inject(method = "handleClientReloadRequest", at = @At("HEAD"), cancellable = true)
    private void apoli$preventReload(ServerPlayer player, ItemStack itemStack, UUID clientStateId, int slotIndex, FireModeInstance mode,
                                     CallbackInfo ci) {
        if (GunPowers.blocks(player, GunPowers.PREVENT_GUN_RELOAD, PointBlankGuns.gunId(itemStack))) ci.cancel();
    }

    @ModifyExpressionValue(method = "handleClientReloadRequest", at = @At(value = "INVOKE",
        target = "Lcom/vicmatskiv/pointblank/item/GunItem;reloadGun(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;Lcom/vicmatskiv/pointblank/item/FireModeInstance;)I"))
    private int apoli$reloaded(int ammo, ServerPlayer player, ItemStack itemStack) {
        if (ammo > 0) PointBlankReloads.onLoaded(player, itemStack);
        return ammo;
    }
}
