package dev.overgrown.apoli.mixin.power;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.power.builtin.ModifyPlayerSpawnHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EndPortalBlock.class)
public abstract class EndPortalExitMixin {

    @WrapOperation(method = "getPortalDestination", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/DimensionTransition$PostDimensionTransition;)Lnet/minecraft/world/level/portal/DimensionTransition;"))
    private DimensionTransition apoli$leaveEnd(ServerPlayer player, boolean alive,
                                               DimensionTransition.PostDimensionTransition after,
                                               Operation<DimensionTransition> original) {
        return ModifyPlayerSpawnHandler.leaveEnd(player, () -> original.call(player, alive, after));
    }
}
