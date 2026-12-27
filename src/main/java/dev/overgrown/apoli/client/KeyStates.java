package dev.overgrown.apoli.client;

import dev.overgrown.apoli.mixin.keybinding.KeyMappingClickCountAccessor;
import dev.overgrown.apoli.mixin.keybinding.ToggleKeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ToggleKeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class KeyStates {

    private KeyStates() {}

    public static boolean down(KeyMapping key, boolean own) {
        if (BlockedKeys.blocks(key)) return false;
        if (ForcedKeys.isForced(key)) return true;
        return own && !ForcedKeys.isReleased(key);
    }

    public static void release(KeyMapping key) {
        if (key instanceof ToggleKeyMapping toggle) ((ToggleKeyMappingAccessor) toggle).apoli$reset();
        else key.setDown(false);
        dropClicks(key);
    }

    public static void resume(KeyMapping key) {
        dropClicks(key);
        if (Minecraft.getInstance().screen != null || !ApoliKeyMappings.isHeld(key)) return;
        if (key instanceof ToggleKeyMapping toggle && ((ToggleKeyMappingAccessor) toggle).apoli$needsToggle().getAsBoolean()) return;
        key.setDown(true);
    }

    public static void dropClicks(KeyMapping key) {
        ((KeyMappingClickCountAccessor) key).apoli$setClickCount(0);
    }
}
