package dev.overgrown.apoli.mixin.projectile;

import dev.overgrown.apoli.entity.FireworkFlight;
import dev.overgrown.apoli.entity.ProjectileHitActions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketMissMixin implements FireworkFlight {

    @Shadow
    private int lifetime;

    @Override
    public void apoli$defaultFlight(RandomSource random) {
        Fireworks fireworks = ((FireworkRocketEntity) (Object) this).getItem().get(DataComponents.FIREWORKS);
        int flight = 1 + (fireworks == null ? 0 : fireworks.flightDuration());
        this.lifetime = 10 * flight + random.nextInt(6) + random.nextInt(7);
    }

    @Inject(method = "tick()V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;explode()V"))
    private void apoli$burstCountsAsMiss(CallbackInfo ci) {
        ((ProjectileHitActions) (Object) this).apoli$burstInAir();
    }
}
