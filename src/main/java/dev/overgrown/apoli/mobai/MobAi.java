package dev.overgrown.apoli.mobai;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** mob AI: apoli:mob_ai and apoli:mob_pathing. */
public final class MobAi {
    private MobAi() {}

    private static boolean registered;
    private static final ResourceLocation LATE = Apoli.id("mob_ai_late");
    private static final Set<Mob> TRACKED = Collections.newSetFromMap(new WeakHashMap<>());

    /** Registers the power types and the server tick hook. */
    public static void register() {
        if (registered) return;
        registered = true;
        if (!PowerTypeRegistry.view().containsKey(MobPathingPower.ID)) PowerTypeRegistry.register(MobPathingPower.ID, new MobPathingPower());
        if (!PowerTypeRegistry.view().containsKey(MobAiPower.ID)) PowerTypeRegistry.register(MobAiPower.ID, new MobAiPower());
        // After Apoli's own end-of-tick listener, which is where powers tick.
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
        ServerTickEvents.END_SERVER_TICK.register(LATE, server -> endServerTick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            TRACKED.clear();
            MobAiPower.clearDeferred();
        });
    }

    static void track(Mob mob) {
        TRACKED.add(mob);
    }

    private static void endServerTick() {
        MobAiPower.runDeferred();
        PlayerAi.endTick();
        if (TRACKED.isEmpty()) return;
        for (Mob mob : new ArrayList<>(TRACKED)) {
            if (mob.isRemoved()) {
                TRACKED.remove(mob);
                continue;
            }
            try {
                MobAiPower.tickStored(mob);
            } catch (RuntimeException ignored) {
            }
            if (MobAiPower.state(mob).applied.isEmpty()) TRACKED.remove(mob);
        }
    }
}
