package dev.overgrown.apoli.mixin.death;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.DeathMessageHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerDeathMessageMixin {

    @WrapWithCondition(method = "die", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private boolean apoli$announceDeath(PlayerList players, Component message, boolean overlay,
                                        @Local(argsOnly = true) DamageSource source) {
        return DeathMessageHandler.announced((ServerPlayer) (Object) this, source);
    }

    @WrapWithCondition(method = "die", at = {
        @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemToTeam(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;)V"),
        @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemToAllExceptTeam(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;)V")
    })
    private boolean apoli$announceDeathToTeams(PlayerList players, Player victim, Component message,
                                               @Local(argsOnly = true) DamageSource source) {
        return DeathMessageHandler.announced((ServerPlayer) (Object) this, source);
    }
}
