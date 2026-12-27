package dev.overgrown.apoli.client.sound;

import dev.overgrown.apoli.mixin.sound.SoundManagerAccessor;
import dev.overgrown.apoli.network.payload.StopSoundS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;

public final class SoundStopper {
    private SoundStopper() {}

    public static void apply(StopSoundS2C payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        boolean own = minecraft.player.getId() == payload.entityId();
        StoppableSounds sounds =
            (StoppableSounds) ((SoundManagerAccessor) minecraft.getSoundManager()).apoli$getSoundEngine();
        sounds.apoli$stopSounds(instance -> matches(payload, instance) && heard(payload, instance, own), payload.fadeOut());
    }

    private static boolean matches(StopSoundS2C payload, SoundInstance instance) {
        return (payload.source() == null || instance.getSource() == payload.source())
            && (payload.sounds().isEmpty() || payload.sounds().contains(instance.getLocation()));
    }

    private static boolean heard(StopSoundS2C payload, SoundInstance instance, boolean own) {
        if (instance.isRelative()) return own;
        if (instance.getAttenuation() == SoundInstance.Attenuation.NONE) return true;
        Sound sound = instance.getSound();
        if (sound == null) return false;
        double range = Math.max(instance.getVolume(), 1.0F) * sound.getAttenuationDistance();
        double x = instance.getX() - payload.x();
        double y = instance.getY() - payload.y();
        double z = instance.getZ() - payload.z();
        return x * x + y * y + z * z < range * range;
    }
}
