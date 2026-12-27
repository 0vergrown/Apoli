package dev.overgrown.apoli.mixin.sound;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.client.sound.SoundFade;
import dev.overgrown.apoli.client.sound.StoppableSounds;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Predicate;

@Mixin(SoundEngine.class)
@Environment(EnvType.CLIENT)
public abstract class SoundEngineFadeMixin implements StoppableSounds {

    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow @Final private Map<SoundInstance, Integer> queuedSounds;

    @Unique
    private final Map<SoundInstance, SoundFade> apoli$fades = new HashMap<>();

    @Shadow
    public abstract void stop(SoundInstance instance);

    @Shadow
    private float calculateVolume(SoundInstance instance) {
        throw new AssertionError();
    }

    @Override
    public void apoli$stopSounds(Predicate<SoundInstance> filter, int fadeOut) {
        for (SoundInstance instance : this.instanceToChannel.keySet()) {
            if (!filter.test(instance)) continue;
            SoundFade fade = this.apoli$fades.get(instance);
            if (fade == null) this.apoli$fades.put(instance, new SoundFade(fadeOut));
            else fade.hurry(fadeOut);
            if (fadeOut == 0) this.stop(instance);
        }
        this.queuedSounds.keySet().removeIf(instance -> instance.isLooping() && filter.test(instance));
    }

    @ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
    private float apoli$fadedVolume(float original, SoundInstance instance) {
        if (this.apoli$fades.isEmpty()) return original;
        SoundFade fade = this.apoli$fades.get(instance);
        return fade == null ? original : original * fade.volume();
    }

    @Inject(method = "tickNonPaused", at = @At("TAIL"))
    private void apoli$fadeSounds(CallbackInfo ci) {
        if (this.apoli$fades.isEmpty()) return;
        Iterator<Map.Entry<SoundInstance, SoundFade>> fades = this.apoli$fades.entrySet().iterator();
        while (fades.hasNext()) {
            Map.Entry<SoundInstance, SoundFade> entry = fades.next();
            SoundInstance instance = entry.getKey();
            ChannelAccess.ChannelHandle channel = this.instanceToChannel.get(instance);
            if (channel == null) {
                this.queuedSounds.remove(instance);
                fades.remove();
                continue;
            }
            entry.getValue().tick();
            if (entry.getValue().silent()) {
                this.stop(instance);
                continue;
            }
            float volume = this.calculateVolume(instance);
            channel.execute(source -> source.setVolume(volume));
        }
    }
}
