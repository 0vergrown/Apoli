package dev.overgrown.apoli.mixin.death;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.power.builtin.DeathMessageHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.CombatEntry;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(CombatTracker.class)
public abstract class CombatTrackerDeathMessageMixin {

    @Shadow @Final private List<CombatEntry> entries;

    @Shadow @Final private LivingEntity mob;

    @ModifyReturnValue(method = "getDeathMessage", at = @At("RETURN"))
    private Component apoli$modifyDeathMessage(Component original) {
        if (this.mob.level().isClientSide()) return original;
        DamageSource source = this.entries.isEmpty()
            ? this.mob.damageSources().generic()
            : this.entries.get(this.entries.size() - 1).source();
        return DeathMessageHandler.modify(this.mob, source, original);
    }
}
