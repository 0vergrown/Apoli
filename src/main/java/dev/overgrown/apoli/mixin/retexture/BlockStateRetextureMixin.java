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
