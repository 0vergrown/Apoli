package dev.overgrown.apoli.client.sound;

import net.minecraft.client.resources.sounds.SoundInstance;

import java.util.function.Predicate;

public interface StoppableSounds {
    void apoli$stopSounds(Predicate<SoundInstance> filter, int fadeOut);
}
