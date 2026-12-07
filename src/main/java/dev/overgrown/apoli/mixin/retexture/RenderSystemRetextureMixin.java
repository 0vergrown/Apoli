package dev.overgrown.apoli.mixin.retexture;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** apoli:replace_texture: textures bound by id (entities, armor, the sun and moon, GUI images) as they're bound. */
@OnlyIn(Dist.CLIENT)
@Mixin(value = RenderSystem.class, remap = false)
public abstract class RenderSystemRetextureMixin {
    @ModifyVariable(method = "_setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V", at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation apoli$replaceTexture(ResourceLocation texture) {
        return RetextureClient.bound(texture);
    }
}
