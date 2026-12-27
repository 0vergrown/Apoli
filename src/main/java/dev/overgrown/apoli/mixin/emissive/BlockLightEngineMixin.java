package dev.overgrown.apoli.mixin.emissive;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.light.EntityLightLayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockLightEngine.class)
@OnlyIn(Dist.CLIENT)
@SuppressWarnings({"rawtypes", "unchecked"})
public abstract class BlockLightEngineMixin extends LightEngine {

    private BlockLightEngineMixin(LightChunkGetter chunkSource, LayerLightSectionStorage storage) {
        super(chunkSource, storage);
    }

    @ModifyReturnValue(method = "getEmission", at = @At("RETURN"))
    private int apoli$entityEmission(int original, long pos, BlockState state) {
        return this.chunkSource instanceof EntityLightLayer lights ? lights.emissionAt(pos) : original;
    }
}
