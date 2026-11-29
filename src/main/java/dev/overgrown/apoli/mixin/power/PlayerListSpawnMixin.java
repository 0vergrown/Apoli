package dev.overgrown.apoli.mixin.power;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler;
import dev.overgrown.apoli.power.builtin.PreventSpawnPointPower;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
public abstract class PlayerListSpawnMixin {

    @ModifyExpressionValue(method = "respawn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;getRespawnPosition()Lnet/minecraft/core/BlockPos;"))
    private BlockPos apoli$modifyPlayerSpawn(BlockPos original, @Local(argsOnly = true) ServerPlayer player) {
        return ModifyPlayerSpawnHandler.respawnPosition(player, original);
    }

    @WrapOperation(method = "respawn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;setRespawnPosition(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/BlockPos;FZZ)V"))
    private void apoli$keepSpawnPoint(ServerPlayer player, ResourceKey<Level> dimension, BlockPos pos, float angle,
                                      boolean forced, boolean sendMessage, Operation<Void> original) {
        PreventSpawnPointPower.allow(() -> original.call(player, dimension, pos, angle, forced, sendMessage));
    }
}
