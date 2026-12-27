package dev.overgrown.apoli.mixin.emissive;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.light.EntityLights;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelLightEngine.class)
@OnlyIn(Dist.CLIENT)
public abstract class LevelLightEngineMixin {

    @ModifyReturnValue(method = "getLayerListener", at = @At("RETURN"))
    private LayerLightEventListener apoli$addEntityLight(LayerLightEventListener original, LightLayer light) {
        return light == LightLayer.BLOCK ? EntityLights.over((LevelLightEngine) (Object) this, original) : original;
    }

    @Inject(method = "checkBlock", at = @At("HEAD"))
    private void apoli$checkEntityLight(BlockPos pos, CallbackInfo ci) {
        EntityLights.blockChanged((LevelLightEngine) (Object) this, pos);
    }
}
