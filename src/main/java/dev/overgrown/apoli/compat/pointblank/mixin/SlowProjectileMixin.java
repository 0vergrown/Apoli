package dev.overgrown.apoli.compat.pointblank.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vicmatskiv.pointblank.entity.SlowProjectile;
import dev.overgrown.apoli.compat.gun.GunConfigs;
import dev.overgrown.apoli.compat.gun.GunPowers;
import dev.overgrown.apoli.compat.pointblank.PointBlankGuns;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SlowProjectile.class)
public abstract class SlowProjectileMixin {

    @ModifyReturnValue(method = "getInitialVelocityBlocksPerTick", at = @At("RETURN"))
    private double apoli$modifySpeed(double speed) {
        if (!(((Projectile) (Object) this).getOwner() instanceof LivingEntity shooter)) return speed;
        return GunPowers.modifyGun(shooter, PointBlankGuns.gunId(shooter.getMainHandItem()), GunConfigs.ModifyGun::bulletSpeed, speed);
    }
}
