package dev.overgrown.apoli.mixin.flag;

import dev.overgrown.apoli.power.builtin.PreventSpawnPointPower;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class PreventSpawnPointMixin {

    @Inject(method = "setRespawnPosition", at = @At("HEAD"), cancellable = true)
    private void apoli$preventSpawnPoint(ResourceKey<Level> dimension, @Nullable BlockPos pos, float angle, boolean forced,
                                         boolean sendMessage, CallbackInfo ci) {
        if (PreventSpawnPointPower.blocks((ServerPlayer) (Object) this, dimension, pos)) ci.cancel();
    }
}
