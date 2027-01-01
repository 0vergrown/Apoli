package dev.overgrown.apoli.mixin.firstperson;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.particle.RenderedPoses;
import dev.overgrown.apoli.compat.replay.Replays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ItemInHandRenderer.class, priority = 500)
@Environment(EnvType.CLIENT)
public abstract class ItemInHandRendererWatchedPlayerMixin {

    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private AbstractClientPlayer apoli$watchedPlayer(AbstractClientPlayer player,
                                                     @Local(argsOnly = true) PoseStack poseStack) {
        RenderedPoses.ensureHands(poseStack);
        return Replays.behindCamera(player);
    }

    @ModifyArg(method = {"renderPlayerArm", "renderMapHand"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/entity/player/PlayerRenderer;renderRightHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;)V"))
    private AbstractClientPlayer apoli$watchedRightArm(AbstractClientPlayer player) {
        return Replays.behindCamera(player);
    }

    @ModifyArg(method = {"renderPlayerArm", "renderMapHand"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/entity/player/PlayerRenderer;renderLeftHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;)V"))
    private AbstractClientPlayer apoli$watchedLeftArm(AbstractClientPlayer player) {
        return Replays.behindCamera(player);
    }
}
