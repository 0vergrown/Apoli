package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.enchantment.ExplodeEffectCodec;
import net.minecraft.world.item.enchantment.effects.ExplodeEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ExplodeEffect.class)
public abstract class ExplodeEffectCodecMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;mapCodec(Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;",
        remap = false))
    private static MapCodec<ExplodeEffect> apoli$optionalCosmetics(MapCodec<ExplodeEffect> original) {
        return ExplodeEffectCodec.CODEC;
    }
}
