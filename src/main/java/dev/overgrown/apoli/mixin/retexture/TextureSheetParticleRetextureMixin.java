package dev.overgrown.apoli.mixin.retexture;

import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextureSheetParticle.class)
public abstract class TextureSheetParticleRetextureMixin {
    @ModifyVariable(method = "setSprite", at = @At("HEAD"), argsOnly = true)
    private TextureAtlasSprite apoli$replaceTexture(TextureAtlasSprite sprite) {
        return RetextureClient.particleSprite(sprite);
    }
}
