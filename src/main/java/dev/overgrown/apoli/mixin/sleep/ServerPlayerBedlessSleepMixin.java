package dev.overgrown.apoli.mixin.sleep;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.entity.sleep.BedlessSleep;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerBedlessSleepMixin {

    @ModifyExpressionValue(method = "startSleepInBed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/dimension/DimensionType;natural()Z"))
    private boolean apoli$sleepInAnyDimension(boolean natural) {
        return natural || BedlessSleep.forced((ServerPlayer) (Object) this);
    }

    @ModifyReturnValue(method = "bedBlocked", at = @At("RETURN"))
    private boolean apoli$noBedToBlock(boolean blocked) {
        return blocked && !BedlessSleep.active((ServerPlayer) (Object) this);
    }

    @ModifyVariable(method = "setRespawnPosition", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean apoli$respawnWithoutBed(boolean forced) {
        return forced || BedlessSleep.settingSpawnPoint((ServerPlayer) (Object) this);
    }
}
