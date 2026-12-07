package dev.overgrown.apoli.mixin.retexture;

import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * apoli:replace_texture: the texture an entity, item or block entity draws with, picked while it's being drawn so swaps
 * with conditions can check it. Only the factories that don't call another one are listed, so nothing is swapped twice.
 */
@OnlyIn(Dist.CLIENT)
@Mixin(RenderType.class)
public abstract class RenderTypeRetextureMixin {
    @ModifyVariable(method = {
        "armorCutoutNoCull", "createArmorDecalCutoutNoCull", "entitySolid", "entityCutout",
        "entityCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;",
        "entityCutoutNoCullZOffset(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;",
        "itemEntityTranslucentCull", "entityTranslucentCull",
        "entityTranslucent(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;",
        "entityTranslucentEmissive(Lnet/minecraft/resources/ResourceLocation;Z)Lnet/minecraft/client/renderer/RenderType;",
        "breezeEyes", "entitySmoothCutout", "entityDecal", "entityNoOutline", "dragonExplosionAlpha", "eyes",
        "breezeWind", "energySwirl"
    }, at = @At("HEAD"), argsOnly = true)
    private static ResourceLocation apoli$replaceTexture(ResourceLocation texture) {
        return RetextureClient.drawnTexture(texture);
    }
}
