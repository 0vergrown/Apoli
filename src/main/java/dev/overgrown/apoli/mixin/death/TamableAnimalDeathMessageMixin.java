package dev.overgrown.apoli.mixin.death;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.DeathMessageHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TamableAnimal.class)
public abstract class TamableAnimalDeathMessageMixin {

    @WrapWithCondition(method = "die", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
    private boolean apoli$tellOwner(LivingEntity owner, Component message,
                                    @Local(argsOnly = true) DamageSource source) {
        return DeathMessageHandler.announced((TamableAnimal) (Object) this, source);
    }
}
