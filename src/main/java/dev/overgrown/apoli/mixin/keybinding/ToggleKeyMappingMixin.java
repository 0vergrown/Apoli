package dev.overgrown.apoli.mixin.keybinding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.overgrown.apoli.client.BlockedKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.ToggleKeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ToggleKeyMapping.class)
public abstract class ToggleKeyMappingMixin {
    @ModifyExpressionValue(method = "setDown", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ToggleKeyMapping;isDown()Z"))
    private boolean apoli$keepBlockedToggle(boolean original) {
        KeyMapping self = (KeyMapping) (Object) this;
        boolean on = ((KeyMappingClickCountAccessor) self).apoli$isOn();
        return BlockedKeys.blocks(self) != on;
    }
}
