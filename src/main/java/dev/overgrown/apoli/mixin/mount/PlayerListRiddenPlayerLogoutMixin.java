package dev.overgrown.apoli.mixin.mount;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerList.class)
public abstract class PlayerListRiddenPlayerLogoutMixin {
    @ModifyExpressionValue(method = "remove(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hasExactlyOnePlayerPassenger()Z"))
    private boolean apoli$keepRiddenPlayer(boolean original, ServerPlayer player) {
        return original && !(player.getRootVehicle() instanceof Player);
    }
}
