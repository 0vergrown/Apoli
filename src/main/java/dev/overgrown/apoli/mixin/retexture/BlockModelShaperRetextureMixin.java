package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** apoli:replace_texture: placed blocks. Chunk building (vanilla's and Sodium's) gets block models here. */
@OnlyIn(Dist.CLIENT)
@Mixin(BlockModelShaper.class)
public abstract class BlockModelShaperRetextureMixin {
    @ModifyReturnValue(method = "getBlockModel", at = @At("RETURN"))
    private BakedModel apoli$replaceTexture(BakedModel model, BlockState state) {
        return RetextureClient.blockModel(state, model);
    }
}
