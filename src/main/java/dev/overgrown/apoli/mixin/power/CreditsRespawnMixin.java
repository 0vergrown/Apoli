package dev.overgrown.apoli.mixin.power;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class CreditsRespawnMixin {

    @WrapOperation(method = "handleClientCommand", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;respawn(Lnet/minecraft/server/level/ServerPlayer;ZLnet/minecraft/world/entity/Entity$RemovalReason;)Lnet/minecraft/server/level/ServerPlayer;"))
    private ServerPlayer apoli$leaveEnd(PlayerList players, ServerPlayer player, boolean alive,
                                        Entity.RemovalReason reason, Operation<ServerPlayer> original) {
        if (!alive) return original.call(players, player, false, reason);
        return ModifyPlayerSpawnHandler.leaveEnd(player, () -> original.call(players, player, true, reason));
    }
}
