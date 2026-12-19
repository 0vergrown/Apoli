package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.enchantment.PlaySoundEffectCodec;
import net.minecraft.world.item.enchantment.effects.PlaySoundEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlaySoundEffect.class)
public abstract class PlaySoundEffectCodecMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;mapCodec(Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;",
        remap = false))
    private static MapCodec<PlaySoundEffect> apoli$soundList(MapCodec<PlaySoundEffect> original) {
        return PlaySoundEffectCodec.wrap(original);
    }
}
