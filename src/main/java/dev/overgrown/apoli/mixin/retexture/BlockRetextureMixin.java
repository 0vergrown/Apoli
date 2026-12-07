package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A block apoli:replace_texture made see-through no longer hides the faces of the blocks behind it. */
@Mixin(Block.class)
public abstract class BlockRetextureMixin {
    @ModifyReturnValue(method = "shouldRenderFace", at = @At("RETURN"))
    private static boolean apoli$keepFaceBehindSeeThrough(boolean render, @Local(argsOnly = true) BlockGetter level,
                                                        @Local(argsOnly = true, ordinal = 1) BlockPos pos) {
        return render || RetextureClient.seeThroughAt(level, pos);
    }
}
