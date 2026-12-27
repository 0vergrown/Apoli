package dev.overgrown.apoli.mixin.keybinding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.BlockedKeys;
import dev.overgrown.apoli.client.KeyStates;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.ToggleKeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ToggleKeyMapping.class)
public abstract class ToggleKeyMappingMixin {
    @ModifyReturnValue(method = "isDown", at = @At("RETURN"))
    private boolean apoli$forcedIsDown(boolean original) {
        return KeyStates.down((KeyMapping) (Object) this, original);
    }

    @ModifyExpressionValue(method = "setDown", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ToggleKeyMapping;isDown()Z"))
    private boolean apoli$keepBlockedToggle(boolean original) {
        KeyMapping self = (KeyMapping) (Object) this;
        boolean on = ((KeyMappingClickCountAccessor) self).apoli$isOn();
        return BlockedKeys.blocks(self) != on;
    }
}
