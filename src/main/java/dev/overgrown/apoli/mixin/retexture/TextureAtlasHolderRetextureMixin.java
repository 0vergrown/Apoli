package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.TextureAtlasHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:replace_texture: GUI sprites, paintings, effect icons and map icons. */
@OnlyIn(Dist.CLIENT)
@Mixin(TextureAtlasHolder.class)
public abstract class TextureAtlasHolderRetextureMixin {
    @ModifyReturnValue(method = "getSprite", at = @At("RETURN"))
    private TextureAtlasSprite apoli$replaceTexture(TextureAtlasSprite sprite) {
        return RetextureClient.atlasSprite(sprite);
    }
}
