package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.render.BodyVisibility;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@OnlyIn(Dist.CLIENT)
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererHiddenBodyMixin {

    @ModifyReturnValue(method = "isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
    private boolean apoli$hideBodyFromViewer(boolean original, LivingEntity rendered) {
        return original && !BodyVisibility.hiddenFromViewer(rendered);
    }
}
