package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ModelPreloader {
    private static final int NEVER = -1;

    private static int prepared = NEVER;

    private ModelPreloader() {}

    public static void tick() {
        int generation = ApoliPowers.generation();
        if (generation == prepared) return;
        prepared = generation;
        Set<ResourceLocation> models = new LinkedHashSet<>();
        Set<ResourceLocation> animations = new LinkedHashSet<>();
        for (Power power : ApoliPowers.view().values()) {
            if (power.config() instanceof CustomModelRenderPower.Config config) {
                if (config.mode() != CustomModelRenderPower.Mode.GEOMETRY) continue;
                config.model().ifPresent(models::add);
            }
            ModelAnimation used = AnimationTriggers.animations(power);
            if (used == null) continue;
            for (ModelAnimation.Entry entry : used.entries()) {
                animations.add(entry.animation());
            }
        }
        List<Runnable> work = new ArrayList<>(CustomModelManager.prepare(models));
        work.addAll(AnimationManager.prepare(animations));
        if (work.isEmpty()) return;
        Util.backgroundExecutor().execute(() -> work.forEach(Runnable::run));
    }

    public static void onResourcesReloaded() {
        CustomModelManager.forget();
        AnimationManager.forget();
        prepared = NEVER;
    }
}
