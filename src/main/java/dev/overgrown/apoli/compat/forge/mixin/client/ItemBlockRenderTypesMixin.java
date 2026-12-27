package dev.overgrown.apoli.compat.forge.mixin.client;

import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemBlockRenderTypes.class)
@Environment(EnvType.CLIENT)
public abstract class ItemBlockRenderTypesMixin {
    @ModifyVariable(method = "getRenderLayers", at = @At("HEAD"), argsOnly = true, remap = false)
    private static BlockState apoli$replaceTexture(BlockState state) {
        return RetextureClient.chunkLayerState(state);
    }
}
