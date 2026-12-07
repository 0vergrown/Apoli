package dev.overgrown.apoli.mixin.retexture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.retexture.RetextureClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A block apoli:replace_texture made see-through, as the renderers see it: it hides no faces behind it and isn't solid
 * for lighting. Renderers that cull faces and light blocks on their own, like Sodium, ask these too. Only views of the
 * client's world are changed, so the server's light and block logic never see it.
 */
@OnlyIn(Dist.CLIENT)
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateRetextureMixin {
    @ModifyReturnValue(method = "getFaceOcclusionShape", at = @At("RETURN"))
    private VoxelShape apoli$hideNothing(VoxelShape shape, BlockGetter level, BlockPos pos) {
        return !shape.isEmpty() && RetextureClient.seeThroughIn(level, (BlockState) (Object) this) ? Shapes.empty() : shape;
    }

    @ModifyReturnValue(method = "isSolidRender", at = @At("RETURN"))
    private boolean apoli$notSolid(boolean solid, BlockGetter level, BlockPos pos) {
        return solid && !RetextureClient.seeThroughIn(level, (BlockState) (Object) this);
    }
}
