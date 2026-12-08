package dev.overgrown.apoli.mixin.retexture;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(RenderSystem.class)
public abstract class RenderSystemRetextureMixin {
    @ModifyVariable(method = "_setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation apoli$replaceTexture(ResourceLocation texture) {
        return RetextureClient.bound(texture);
    }
}
