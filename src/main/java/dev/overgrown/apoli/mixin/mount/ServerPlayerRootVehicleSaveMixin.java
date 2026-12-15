package dev.overgrown.apoli.mixin.mount;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerRootVehicleSaveMixin {
    @ModifyExpressionValue(method = "addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hasExactlyOnePlayerPassenger()Z"))
    private boolean apoli$skipPlayerRootVehicle(boolean original) {
        return original && !(((ServerPlayer) (Object) this).getRootVehicle() instanceof Player);
    }
}
