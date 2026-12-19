package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.enchantment.FishingLureAccess;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHook.class)
public abstract class FishingHookLureMixin implements FishingLureAccess {
    @Unique
    private int apoli$lureTicks;

    @Override
    public void apoli$setLureTicks(int ticks) {
        this.apoli$lureTicks = Math.max(0, ticks);
    }

    @Definition(id = "lureSpeed", field = "Lnet/minecraft/world/entity/projectile/FishingHook;lureSpeed:I")
    @Expression("this.lureSpeed * 20 * 5")
    @ModifyExpressionValue(method = "catchingFish", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int apoli$lureReduction(int ticks) {
        return ticks + this.apoli$lureTicks;
    }
}
