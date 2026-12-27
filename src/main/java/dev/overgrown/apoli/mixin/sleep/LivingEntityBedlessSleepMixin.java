package dev.overgrown.apoli.mixin.sleep;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.entity.sleep.BedlessSleep;
import dev.overgrown.apoli.entity.sleep.SleepingBody;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntity.class, priority = 1500)
public abstract class LivingEntityBedlessSleepMixin {

    @Inject(method = "setPosToBed", at = @At("HEAD"), cancellable = true)
    private void apoli$sleepOnTheSpot(BlockPos pos, CallbackInfo ci) {
        if (BedlessSleep.active((LivingEntity) (Object) this)) ci.cancel();
    }

    @ModifyReturnValue(method = "getBedOrientation", at = @At("RETURN"))
    private Direction apoli$faceWithoutBed(Direction original) {
        Direction facing = BedlessSleep.facing((LivingEntity) (Object) this);
        return facing != null ? facing : original;
    }

    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;isImmobile()Z"))
    private boolean apoli$holdStillAsleep(boolean original) {
        return original || BedlessSleep.holdsStill((LivingEntity) (Object) this);
    }

    @ModifyReturnValue(method = "getDimensions", at = @At("RETURN"))
    private EntityDimensions apoli$sleepingHitbox(EntityDimensions original, Pose pose) {
        if (pose != Pose.SLEEPING) return original;
        LivingEntity self = (LivingEntity) (Object) this;
        return self instanceof Player || !BedlessSleep.active(self) ? original : SleepingBody.hitbox(self);
    }

    @Inject(method = "stopSleeping", at = @At("TAIL"))
    private void apoli$endBedlessSleep(CallbackInfo ci) {
        BedlessSleep.onStopSleeping((LivingEntity) (Object) this);
    }
}
