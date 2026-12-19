package dev.overgrown.apoli.mixin.damage;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.network.VelocityUpdater;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
public abstract class LivingEntityHitVelocityMixin {

    @WrapMethod(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z")
    private boolean apoli$velocityAfterKnockback(DamageSource source, float amount, Operation<Boolean> original) {
        if (((LivingEntity) (Object) this).level().isClientSide()) return original.call(source, amount);
        VelocityUpdater.enterHit();
        try {
            return original.call(source, amount);
        } finally {
            VelocityUpdater.exitHit();
        }
    }
}
