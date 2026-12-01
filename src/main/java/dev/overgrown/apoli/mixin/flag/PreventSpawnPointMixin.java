package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.overgrown.apoli.power.builtin.PreventSpawnPointPower;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayer.class)
public abstract class PreventSpawnPointMixin {

    @WrapMethod(method = "copyRespawnPosition")
    private void apoli$keepSpawnPoint(ServerPlayer player, Operation<Void> original) {
        PreventSpawnPointPower.allow(() -> original.call(player));
    }
}
