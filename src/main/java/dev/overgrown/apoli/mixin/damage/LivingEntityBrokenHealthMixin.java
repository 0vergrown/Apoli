package dev.overgrown.apoli.mixin.damage;

import dev.overgrown.apoli.Apoli;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityBrokenHealthMixin {

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void apoli$repairBrokenHealth(CompoundTag tag, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (Float.isNaN(self.getAbsorptionAmount())) self.setAbsorptionAmount(0.0F);
        if (!Float.isNaN(self.getHealth())) return;
        self.setHealth(self.getMaxHealth());
        Apoli.LOGGER.warn("[Apoli] {} was saved with a health value that is not a number, so it was healed.", self.getStringUUID());
    }
}
