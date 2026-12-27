package dev.overgrown.apoli.access;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Map;

public interface FinishingItem {

    void apoli$addFinishingItem(int change);

    Map<MobEffect, MobEffectInstance> apoli$withholdEffects();

    void apoli$returnEffects(Map<MobEffect, MobEffectInstance> kept);
}
