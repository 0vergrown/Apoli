package dev.overgrown.apoli.mixin.keybinding;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.Supplier;

@Mixin(KeyMapping.class)
public abstract class KeyMappingLiveNameMixin {
    @Shadow
    @Final
    private static Map<String, KeyMapping> ALL;

    @ModifyReturnValue(method = "createNameSupplier", at = @At("RETURN"))
    private static Supplier<Component> apoli$followKeybind(Supplier<Component> original, String name) {
        return () -> {
            KeyMapping current = ALL.get(name);
            return current == null ? original.get() : current.getTranslatedKeyMessage();
        };
    }
}
