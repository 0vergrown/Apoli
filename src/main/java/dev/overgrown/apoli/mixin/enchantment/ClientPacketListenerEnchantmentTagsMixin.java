package dev.overgrown.apoli.mixin.enchantment;

import dev.overgrown.apoli.client.EnchantmentClientTags;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundUpdateTagsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerEnchantmentTagsMixin {
    @Inject(method = "handleUpdateTags", at = @At("TAIL"))
    private void apoli$captureEnchantmentTags(ClientboundUpdateTagsPacket packet, CallbackInfo ci) {
        EnchantmentClientTags.capture(packet.getTags().get(Registries.ENCHANTMENT));
    }
}
