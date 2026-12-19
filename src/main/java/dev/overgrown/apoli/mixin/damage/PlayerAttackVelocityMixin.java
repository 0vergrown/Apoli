package dev.overgrown.apoli.mixin.damage;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.network.VelocityUpdater;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
public abstract class PlayerAttackVelocityMixin {

    @WrapMethod(method = "attack(Lnet/minecraft/world/entity/Entity;)V")
    private void apoli$velocityAfterAttackKnockback(Entity target, Operation<Void> original) {
        if (((Player) (Object) this).level().isClientSide()) {
            original.call(target);
            return;
        }
        VelocityUpdater.enterHit();
        try {
            original.call(target);
        } finally {
            VelocityUpdater.exitHit();
        }
    }
}
