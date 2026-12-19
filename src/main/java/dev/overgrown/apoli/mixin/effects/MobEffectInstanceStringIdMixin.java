package dev.overgrown.apoli.mixin.effects;

import dev.overgrown.apoli.effects.CustomMobEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceStringIdMixin {
    @Shadow
    public abstract MobEffect getEffect();

    @Shadow
    private static MobEffectInstance loadSpecifiedEffect(MobEffect effect, CompoundTag tag) {
        throw new AssertionError();
    }

    @Inject(method = "save", at = @At("TAIL"))
    private void apoli$saveCustomId(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        if (getEffect() instanceof CustomMobEffect custom) tag.putString(CustomMobEffect.NBT_ID, custom.id.toString());
    }

    @Inject(method = "load", at = @At("HEAD"), cancellable = true)
    private static void apoli$loadCustomId(CompoundTag tag, CallbackInfoReturnable<MobEffectInstance> cir) {
        if (!tag.contains(CustomMobEffect.NBT_ID, Tag.TAG_STRING)) return;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(CustomMobEffect.NBT_ID));
        MobEffect effect = id == null ? null : BuiltInRegistries.MOB_EFFECT.get(id);
        cir.setReturnValue(effect == null ? null : loadSpecifiedEffect(effect, tag));
    }
}
