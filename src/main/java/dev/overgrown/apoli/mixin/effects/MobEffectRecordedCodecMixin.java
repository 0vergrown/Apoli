package dev.overgrown.apoli.mixin.effects;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.compat.replay.RecordedEffects;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MobEffect.class)
public abstract class MobEffectRecordedCodecMixin {

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/codec/ByteBufCodecs;holderRegistry(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/network/codec/StreamCodec;"))
    private static StreamCodec<RegistryFriendlyByteBuf, Holder<MobEffect>> apoli$readRecordings(
        StreamCodec<RegistryFriendlyByteBuf, Holder<MobEffect>> known) {
        return new RecordedEffects(known);
    }
}
