package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.geckolib.GeckoLibCompat;
import dev.overgrown.apoli.compat.replay.ReplayProgress;
import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.network.payload.TriggerAnimationS2C;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower;
import dev.overgrown.apoli.power.builtin.ModifyPlayerModelPower;
import dev.overgrown.apoli.power.builtin.MultiplePower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class AnimationTriggers {
    private AnimationTriggers() {}

    public static void receive(TriggerAnimationS2C payload) {
        ReplayProgress.changes(payload.entityId());
        play(payload, ModCompat.GECKOLIB);
    }

    public static void repeat(TriggerAnimationS2C payload) {
        play(payload, false);
    }

    private static void play(TriggerAnimationS2C payload, boolean geckoLibToo) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(payload.entityId());
        if (entity == null) return;
        List<ModelAnimation> only = payload.power() == null ? null : collect(payload.power(), new ArrayList<>(1));
        boolean geckoLib = geckoLibToo && only == null;
        ClientDisguiseManager.forEachBody(entity, body -> {
            AnimationPlayback.trigger(body, entity.tickCount, payload.trigger(), payload.controller(), only, payload.stop());
            if (geckoLib) GeckoLibCompat.play(body, payload.controller(), payload.trigger(), payload.stop());
        });
    }

    @Nullable
    static ModelAnimation animations(Power power) {
        if (power.config() instanceof CustomModelRenderPower.Config config) return config.animations().orElse(null);
        if (power.config() instanceof ModifyPlayerModelPower.Config config) return config.animations().orElse(null);
        return null;
    }

    private static List<ModelAnimation> collect(ResourceLocation powerId, List<ModelAnimation> out) {
        Power power = ApoliPowers.get(powerId);
        if (power == null) return out;
        if (power.config() instanceof MultiplePower.Cfg multiple) {
            for (ResourceLocation subPower : multiple.subPowerIds()) {
                collect(subPower, out);
            }
            return out;
        }
        ModelAnimation animations = animations(power);
        if (animations != null) out.add(animations);
        return out;
    }
}
