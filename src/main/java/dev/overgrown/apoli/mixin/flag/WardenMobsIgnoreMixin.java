package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.power.builtin.MobsIgnorePower;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Warden.class)
public abstract class WardenMobsIgnoreMixin {

    @ModifyReturnValue(method = "canTargetEntity", at = @At("RETURN"))
    private boolean apoli$mobsIgnore(boolean original, @Nullable Entity entity) {
        if (!original || !(entity instanceof LivingEntity living)) return original;
        return !MobsIgnorePower.ignores((Warden) (Object) this, living);
    }
}
