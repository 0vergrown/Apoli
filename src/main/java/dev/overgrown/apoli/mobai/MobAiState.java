package dev.overgrown.apoli.mobai;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MobAiState {
    long pathStamp = Long.MIN_VALUE;
    MobPathingPower.Config path;
    long aiStamp = Long.MIN_VALUE;
    final List<MobAiPower.Config> ai = new ArrayList<>(1);
    final Map<ResourceLocation, MobAiPower.Applied> applied = new HashMap<>(2);
    final Set<Goal> addedGoals = Collections.newSetFromMap(new IdentityHashMap<>(4));
    Boolean brainMob;
    boolean injectedAttackDamage;
    int replaced;

    public interface Holder {
        MobAiState apoli$mobAiState();

        MobAiState apoli$existingMobAiState();
    }
}
