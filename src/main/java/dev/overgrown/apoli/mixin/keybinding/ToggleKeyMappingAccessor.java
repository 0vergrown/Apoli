package dev.overgrown.apoli.mixin.keybinding;

import net.minecraft.client.ToggleKeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.function.BooleanSupplier;

@Mixin(ToggleKeyMapping.class)
public interface ToggleKeyMappingAccessor {
    @Accessor("needsToggle")
    BooleanSupplier apoli$needsToggle();

    @Invoker("reset")
    void apoli$reset();
}
