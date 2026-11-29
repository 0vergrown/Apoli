package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.access.KnownMovement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMovementMixin {

    @WrapOperation(method = {"handleMovePlayer", "handleMoveVehicle"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V"))
    private void apoli$recordMovement(ServerPlayer player, double dx, double dy, double dz, Operation<Void> original) {
        if (player instanceof KnownMovement known) known.apoli$recordMovement(dx, dy, dz);
        original.call(player, dx, dy, dz);
    }
}
