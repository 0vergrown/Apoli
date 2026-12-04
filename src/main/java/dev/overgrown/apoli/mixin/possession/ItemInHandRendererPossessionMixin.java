package dev.overgrown.apoli.mixin.possession;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.overgrown.apoli.client.possession.ClientPossession;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
@Environment(EnvType.CLIENT)
public abstract class ItemInHandRendererPossessionMixin {

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void apoli$watcherHasNoHands(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers,
                                         LocalPlayer player, int light, CallbackInfo ci) {
        if (ClientPossession.watching()) ci.cancel();
    }
}
