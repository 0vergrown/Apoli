package dev.overgrown.apoli.mixin.power;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.power.builtin.ActionOnTotemPopPower;
import dev.overgrown.apoli.power.builtin.PreventTotemPopHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityTotemMixin {

    @ModifyExpressionValue(
        method = "checkTotemDeathProtection",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z")
    )
    private boolean apoli$preventTotemPop(boolean original, DamageSource source) {
        return original && !PreventTotemPopHandler.blocks((LivingEntity) (Object) this, source);
    }

    @ModifyExpressionValue(
        method = "hurt",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;checkTotemDeathProtection(Lnet/minecraft/world/damagesource/DamageSource;)Z")
    )
    private boolean apoli$totemPopped(boolean popped, DamageSource source, float amount) {
        if (popped) ActionOnTotemPopPower.fire((LivingEntity) (Object) this, source);
        return popped;
    }
}
