package dev.overgrown.apoli.compat.pointblank.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.compat.gun.GunConfigs;
import dev.overgrown.apoli.compat.gun.GunHit;
import dev.overgrown.apoli.compat.gun.GunPowers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Point Blank hits use the vanilla knockback of the hurt they cause.
@Mixin(LivingEntity.class)
public abstract class LivingEntityKnockbackMixin {

    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void apoli$gunKnockback(LivingEntity self, double strength, double x, double z, Operation<Void> original, DamageSource source,
                                    float amount) {
        GunHit.Info hit = GunHit.matching(source);
        if (hit != null && hit.bullet() == null && source.getEntity() instanceof LivingEntity shooter) {
            strength = GunPowers.modifyGun(shooter, hit.gun(), GunConfigs.ModifyGun::knockback, strength);
        }
        original.call(self, strength, x, z);
    }
}
