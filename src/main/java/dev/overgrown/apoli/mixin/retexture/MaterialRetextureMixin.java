package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:replace_texture: sprites drawn by name, like chests, signs, beds, banners, shulker boxes and shields. */
@OnlyIn(Dist.CLIENT)
@Mixin(Material.class)
public abstract class MaterialRetextureMixin {
    @ModifyReturnValue(method = "sprite", at = @At("RETURN"))
    private TextureAtlasSprite apoli$replaceTexture(TextureAtlasSprite sprite) {
        return RetextureClient.atlasSprite(sprite);
    }
}
