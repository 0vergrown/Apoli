package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.enchantment.FishingLureAccess;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(FishingHook.class)
public abstract class FishingHookLureMixin implements FishingLureAccess {
    @Unique
    private int apoli$lureTicks;

    @Override
    public void apoli$setLureTicks(int ticks) {
        this.apoli$lureTicks = Math.max(0, ticks);
    }

    @ModifyExpressionValue(method = "catchingFish", slice = @Slice(from = @At(value = "CONSTANT", args = "intValue=600")),
        at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/util/Mth;nextInt(Lnet/minecraft/util/RandomSource;II)I"))
    private int apoli$lureReduction(int ticks) {
        return ticks - this.apoli$lureTicks;
    }
}
