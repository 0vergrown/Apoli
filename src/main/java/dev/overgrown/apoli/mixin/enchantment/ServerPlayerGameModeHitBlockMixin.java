package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeHitBlockMixin {
    @Shadow
    protected ServerLevel level;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Inject(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;attack(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)V"))
    private void apoli$hitBlock(CallbackInfo ci, @Local(argsOnly = true) BlockPos pos, @Local BlockState state) {
        if (!EnchantmentEngine.active()) return;
        ServerPlayer holder = this.player;
        EnchantmentEngine.onHitBlock(this.level, holder.getMainHandItem(), holder, holder, EquipmentSlot.MAINHAND, Vec3.atCenterOf(pos), state,
            item -> holder.broadcastBreakEvent(EquipmentSlot.MAINHAND));
    }
}
