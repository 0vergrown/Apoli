package dev.overgrown.apoli.compat.forge.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.power.builtin.PhasingPower;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ScreenEffectRenderer.class)
@Environment(EnvType.CLIENT)
public abstract class ScreenEffectPhasingMixin {
    @ModifyExpressionValue(method = "renderScreenEffect", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;getOverlayBlock(Lnet/minecraft/world/entity/player/Player;)Lorg/apache/commons/lang3/tuple/Pair;",
        remap = false))
    private static @Nullable Pair<BlockState, BlockPos> apoli$suppressInWallOverlayWhilePhasing(@Nullable Pair<BlockState, BlockPos> original) {
        return original == null || PhasingPower.isPhasing(Minecraft.getInstance().getCameraEntity()) ? null : original;
    }
}
