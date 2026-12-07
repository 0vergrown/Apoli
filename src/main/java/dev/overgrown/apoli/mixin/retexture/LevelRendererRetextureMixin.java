package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Faces seen through a block apoli:replace_texture made see-through take the light around it, not its own dark inside. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererRetextureMixin {
    @ModifyReturnValue(method = "getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
        at = @At("RETURN"))
    private static int apoli$lightInsideSeeThrough(int light, @Local(argsOnly = true) BlockAndTintGetter level,
                                                 @Local(argsOnly = true) BlockPos pos) {
        return RetextureClient.lightInside(level, pos, light);
    }
}
