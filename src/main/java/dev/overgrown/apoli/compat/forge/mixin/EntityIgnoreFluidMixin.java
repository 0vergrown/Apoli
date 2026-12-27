package dev.overgrown.apoli.compat.forge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.IgnoreFluidPower;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public abstract class EntityIgnoreFluidMixin {
    @ModifyExpressionValue(method = "updateFluidHeightAndDoFluidPushing(Ljava/util/function/Predicate;)V",
        at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z", remap = false), remap = false)
    private boolean apoli$ignoreFluidBlock(boolean original, @Local FluidState fluid, @Local BlockPos.MutableBlockPos pos) {
        return original && IgnoreFluidPower.affects((Entity) (Object) this, fluid, pos);
    }

    @ModifyExpressionValue(method = "updateFluidHeightAndDoFluidPushing()V",
        at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidType;isAir()Z", remap = false), remap = false)
    private boolean apoli$ignoreFluidBlockUnfiltered(boolean air, @Local FluidState fluid, @Local BlockPos.MutableBlockPos pos) {
        return air || !IgnoreFluidPower.affects((Entity) (Object) this, fluid, pos);
    }
}
