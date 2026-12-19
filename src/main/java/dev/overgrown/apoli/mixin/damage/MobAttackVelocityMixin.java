package dev.overgrown.apoli.mixin.damage;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.network.VelocityUpdater;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Mob.class)
public abstract class MobAttackVelocityMixin {

    @WrapMethod(method = "doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z")
    private boolean apoli$velocityAfterAttackKnockback(Entity target, Operation<Boolean> original) {
        if (((Mob) (Object) this).level().isClientSide()) return original.call(target);
        VelocityUpdater.enterHit();
        try {
            return original.call(target);
        } finally {
            VelocityUpdater.exitHit();
        }
    }
}
