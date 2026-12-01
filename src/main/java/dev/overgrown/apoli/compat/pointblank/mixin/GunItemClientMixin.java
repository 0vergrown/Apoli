package dev.overgrown.apoli.compat.pointblank.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.vicmatskiv.pointblank.item.GunItem;
import dev.overgrown.apoli.compat.gun.GunConfigs;
import dev.overgrown.apoli.compat.gun.GunPowers;
import dev.overgrown.apoli.compat.pointblank.PointBlankGuns;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GunItem.class)
public abstract class GunItemClientMixin {

    @ModifyExpressionValue(method = "acquireHitScan", at = @At(value = "INVOKE",
        target = "Lcom/vicmatskiv/pointblank/item/GunItem;getMaxClientShootingDistance(Lnet/minecraft/world/item/ItemStack;Lcom/vicmatskiv/pointblank/client/GunClientState;)D"))
    private double apoli$modifyRange(double distance, Player player, ItemStack itemStack) {
        return GunPowers.modifyGun(player, PointBlankGuns.gunId(itemStack), GunConfigs.ModifyGun::effectiveRange, distance);
    }
}
