package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:replace_texture: a solid block given a texture with clear pixels is drawn in the cutout layer. */
@Mixin(ItemBlockRenderTypes.class)
public abstract class ItemBlockRenderTypesRetextureMixin {
    @ModifyReturnValue(method = "getChunkRenderType", at = @At("RETURN"))
    private static RenderType apoli$replaceTexture(RenderType layer, BlockState state) {
        return RetextureClient.chunkLayer(state, layer);
    }
}
