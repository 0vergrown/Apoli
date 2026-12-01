package dev.overgrown.apoli.compat.tacz.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import dev.overgrown.apoli.compat.gun.GunPowers;
import dev.overgrown.apoli.compat.tacz.TaczGuns;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// ammo_save_chance. Guns fed from the inventory don't take the round; for others it goes back into the magazine, also
// when it came from the barrel.
@Mixin(ModernKineticGunScriptAPI.class)
public abstract class ModernKineticGunScriptAPIMixin {

    @Shadow private LivingEntity shooter;

    @Shadow private ItemStack itemStack;

    @WrapOperation(method = "reduceAmmoOnce", at = @At(value = "INVOKE",
        target = "Lcom/tacz/guns/item/ModernKineticGunScriptAPI;consumeAmmoFromPlayer(I)I"))
    private int apoli$saveInventoryAmmo(ModernKineticGunScriptAPI self, int amount, Operation<Integer> original) {
        return GunPowers.savesAmmo(shooter, TaczGuns.gunId(itemStack)) ? amount : original.call(self, amount);
    }

    @ModifyReturnValue(method = "reduceAmmoOnce", at = @At("RETURN"))
    private boolean apoli$saveAmmo(boolean used) {
        IGun gun = IGun.getIGunOrNull(itemStack);
        if (used && gun != null && !gun.useInventoryAmmo(itemStack) && GunPowers.savesAmmo(shooter, TaczGuns.gunId(itemStack))) {
            gun.setCurrentAmmoCount(itemStack, gun.getCurrentAmmoCount(itemStack) + 1);
        }
        return used;
    }
}
