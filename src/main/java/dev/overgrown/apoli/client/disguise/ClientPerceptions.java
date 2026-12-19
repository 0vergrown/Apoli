package dev.overgrown.apoli.client.disguise;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.builtin.entity.ModifyEntityDataAction;
import dev.overgrown.apoli.client.ClientPowerState;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.builtin.ModifyEntityRenderPower;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ClientPerceptions {
    private ClientPerceptions() {}

    private static final int EVICT_AFTER = 40;

    private static final Int2ObjectOpenHashMap<Entry> ENTRIES = new Int2ObjectOpenHashMap<>();
    private static final List<ResourceLocation> ACTIVE_IDS = new ArrayList<>();
    private static final List<Power> ACTIVE = new ArrayList<>();

    private static boolean active;
    private static int tick;
    @Nullable
    private static Entity holder;

    private static final class Entry {
        int checked = Integer.MIN_VALUE;
        int seen;
        @Nullable
        Power power;
        @Nullable
        Entity dummy;
        boolean tickable = true;
        boolean ownsPowers;
    }

    public static void tick(Minecraft mc) {
        tick++;
        ACTIVE.clear();
        ACTIVE_IDS.clear();
        holder = null;
        ClientLevel level = mc.level;
        Player player = mc.player;
        if (level != null && player != null && ModifyEntityRenderPower.inUse()) collectActive(player);
        active = !ACTIVE.isEmpty();
        if (!active) {
            if (!ENTRIES.isEmpty()) clear();
            return;
        }
        holder = player;
        if (ENTRIES.isEmpty()) return;
        boolean paused = mc.isPaused();
        for (ObjectIterator<Int2ObjectMap.Entry<Entry>> it = ENTRIES.int2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Int2ObjectMap.Entry<Entry> mapEntry = it.next();
            int netId = mapEntry.getIntKey();
            Entry entry = mapEntry.getValue();
            if (tick - entry.seen > EVICT_AFTER) {
                release(netId, entry);
                it.remove();
                continue;
            }
            Entity dummy = entry.dummy;
            if (paused || dummy == null) continue;
            if (dummy.level() != level) {
                release(netId, entry);
                it.remove();
                continue;
            }
            Entity actor = level.getEntity(netId);
            if (actor == null) continue;
            entry.tickable = ClientDisguiseManager.advance(actor, dummy, entry.tickable, dummy.getType());
        }
    }

    private static void collectActive(Player player) {
        PowerContainer container = PowerContainer.of(player);
        if (container == null || container.isEmpty()) return;
        List<ResourceLocation> powers = container.powersOfType(ApoliIds.MODIFY_ENTITY_RENDER);
        if (powers.isEmpty()) return;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null || !(power.config() instanceof ModifyEntityRenderPower.Config)) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(player, player.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            ACTIVE.add(power);
            ACTIVE_IDS.add(powerId);
        }
    }

    @Nullable
    public static Entity dummyFor(Entity seen) {
        if (!active) return null;
        int netId = seen.getId();
        if (netId < 0) return null;
        Entity viewer = holder;
        if (viewer == null || viewer.level() != seen.level()) return null;
        Entry entry = ENTRIES.get(netId);
        if (entry == null) {
            entry = new Entry();
            ENTRIES.put(netId, entry);
        }
        entry.seen = tick;
        if (entry.checked != tick) {
            entry.checked = tick;
            evaluate(netId, entry, viewer, seen);
        }
        Entity dummy = entry.dummy;
        if (dummy == null) return null;
        ClientDisguiseManager.mirrorPose(seen, dummy);
        return dummy;
    }

    @Nullable
    public static Entity activeDummy(Entity seen) {
        if (!active || ENTRIES.isEmpty()) return null;
        Entry entry = ENTRIES.get(seen.getId());
        return entry == null ? null : entry.dummy;
    }

    public static void clear() {
        if (!ENTRIES.isEmpty()) {
            for (Int2ObjectMap.Entry<Entry> mapEntry : ENTRIES.int2ObjectEntrySet()) {
                release(mapEntry.getIntKey(), mapEntry.getValue());
            }
            ENTRIES.clear();
        }
        ACTIVE.clear();
        ACTIVE_IDS.clear();
        active = false;
        holder = null;
    }

    private static void evaluate(int netId, Entry entry, Entity viewer, Entity seen) {
        Power matched = null;
        ResourceLocation matchedId = null;
        for (int i = 0; i < ACTIVE.size(); i++) {
            Power power = ACTIVE.get(i);
            if (((ModifyEntityRenderPower.Config) power.config()).matches(viewer, seen)) {
                matched = power;
                matchedId = ACTIVE_IDS.get(i);
                break;
            }
        }
        if (matched == entry.power && (matched == null || entry.dummy == null || entry.dummy.level() == seen.level())) {
            return;
        }
        release(netId, entry);
        entry.power = matched;
        if (matched == null) return;
        ModifyEntityRenderPower.Config cfg = (ModifyEntityRenderPower.Config) matched.config();
        Entity dummy = create(seen, cfg);
        if (dummy == null) return;
        ClientDisguiseManager.prepareDummy(dummy, netId);
        ClientDisguiseManager.mirrorState(seen, dummy);
        ClientDisguiseManager.mirrorPose(seen, dummy);
        entry.dummy = dummy;
        entry.tickable = true;
        if (!cfg.powers().isEmpty()) {
            Map<ResourceLocation, Set<ResourceLocation>> granted = new HashMap<>();
            Set<ResourceLocation> source = Set.of(matchedId);
            for (int i = 0; i < cfg.powers().size(); i++) granted.put(cfg.powers().get(i), source);
            ClientPowerState.putLocalEntityPowers(ClientDisguiseManager.dummyId(netId), granted);
            entry.ownsPowers = true;
        }
    }

    private static void release(int netId, Entry entry) {
        if (entry.ownsPowers) {
            ClientPowerState.removeEntity(ClientDisguiseManager.dummyId(netId));
            entry.ownsPowers = false;
        }
        entry.dummy = null;
        entry.power = null;
    }

    @Nullable
    private static Entity create(Entity seen, ModifyEntityRenderPower.Config cfg) {
        try {
            EntityType<?> type = cfg.entityType().isPresent()
                ? BuiltInRegistries.ENTITY_TYPE.getOptional(cfg.entityType().get()).orElse(null)
                : seen.getType();
            if (type == null) return null;
            Entity dummy = type.create(seen.level());
            if (dummy == null) return null;
            CompoundTag base = cfg.entityType().isEmpty() ? seen.saveWithoutId(new CompoundTag()) : null;
            if (base == null && dummy instanceof Mob mob && seen instanceof LivingEntity living && living.isBaby()) {
                mob.setBaby(true);
            }
            if (cfg.nbt().isPresent()) {
                if (base == null) base = dummy.saveWithoutId(new CompoundTag());
                base.merge(cfg.nbt().get().tag());
            }
            if (base != null) dummy.load(base);
            List<ModifyEntityDataAction.Cfg> data = cfg.entityData();
            for (int i = 0; i < data.size(); i++) ModifyEntityDataAction.apply(data.get(i), dummy);
            return dummy;
        } catch (Throwable t) {
            Apoli.LOGGER.warn("[Apoli] Could not build the perceived entity for {}", seen.getType(), t);
            return null;
        }
    }
}
