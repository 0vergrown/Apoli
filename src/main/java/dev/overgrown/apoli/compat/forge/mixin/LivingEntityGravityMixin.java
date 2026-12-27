package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.power.builtin.ModifyFallingHandler;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityGravityMixin {
    @ModifyExpressionValue(method = "travel(Lnet/minecraft/world/phys/Vec3;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;getValue()D", ordinal = 0))
    private double apoli$modifyFallingGravity(double original) {
        LivingEntity self = (LivingEntity) (Object) this;
        double gravity = ModifyFallingHandler.modifyGravity(self, original);
        return gravity != original && self.hasEffect(MobEffects.SLOW_FALLING) ? original : gravity;
    }
}
