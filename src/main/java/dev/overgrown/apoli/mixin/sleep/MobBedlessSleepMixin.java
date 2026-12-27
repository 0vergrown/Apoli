package dev.overgrown.apoli.mixin.sleep;

import dev.overgrown.apoli.entity.sleep.BedlessSleep;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobBedlessSleepMixin {

    @Inject(method = "playAmbientSound", at = @At("HEAD"), cancellable = true)
    private void apoli$silentAsleep(CallbackInfo ci) {
        if (BedlessSleep.holdsStill((Mob) (Object) this)) ci.cancel();
    }
}
