package dev.overgrown.apoli.keybind;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HeldKeys {
    public interface ClientLookup {
        boolean isHeld(Entity entity, String key, int grace);
    }

    public static final int MAX_GRACE = 40;
    public static final String HORIZONTAL_COLLISION = "apoli:horizontal_collision";

    private static final Map<UUID, Set<String>> SERVER = new ConcurrentHashMap<>();
    private static final Set<UUID> COLLIDING = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Map<String, Integer>> FORCED = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Long>> RELEASED = new ConcurrentHashMap<>();
    private static final Map<UUID, PressLog> PRESSES = new ConcurrentHashMap<>();
    private static final int PRESS_LOG_SIZE = 16;
    private static final long PRESS_MAX_AGE = 2;
    private static volatile ClientLookup clientLookup;

    private HeldKeys() {}

    public static void setServerHeld(Entity owner, Collection<String> keys) {
        keys = splitCollision(owner.getUUID(), keys);
        if (dev.overgrown.apoli.dev.DevMode.isEnabled(owner)) reportChange(owner, keys);
        MinecraftServer server = owner.level().getServer();
        long tick = server == null ? Long.MIN_VALUE : server.getTickCount();
        recordReleases(owner.getUUID(), keys, tick);
        recordPresses(owner.getUUID(), keys, tick);
        setServerHeld(owner.getUUID(), keys);
    }

    private static Collection<String> splitCollision(UUID owner, Collection<String> keys) {
        if (keys == null || !keys.contains(HORIZONTAL_COLLISION)) {
            if (!COLLIDING.isEmpty()) COLLIDING.remove(owner);
            return keys;
        }
        COLLIDING.add(owner);
        List<String> rest = new ArrayList<>(keys);
        rest.remove(HORIZONTAL_COLLISION);
        return rest;
    }

    public static boolean collidingHorizontally(UUID entity) {
        return !COLLIDING.isEmpty() && COLLIDING.contains(entity);
    }

    private static void recordPresses(UUID player, Collection<String> keys, long tick) {
        if (tick == Long.MIN_VALUE || keys == null || keys.isEmpty()) return;
        Set<String> before = SERVER.get(player);
        PressLog log = null;
        for (String key : keys) {
            if (before != null && before.contains(key)) continue;
            if (log == null) log = PRESSES.computeIfAbsent(player, u -> new PressLog());
            log.add(key, tick);
        }
    }

    public static void drainPresses(UUID player, long now, List<String> out) {
        PressLog log = PRESSES.get(player);
        if (log == null) return;
        log.drain(now - PRESS_MAX_AGE, out);
    }

    public static boolean justReleased(UUID player, String key, long now) {
        if (now == Long.MIN_VALUE) return false;
        Map<String, Long> released = RELEASED.get(player);
        if (released == null) return false;
        Long at = released.get(key);
        return at != null && at == now;
    }

    private static final class PressLog {
        private final String[] keys = new String[PRESS_LOG_SIZE];
        private final long[] ticks = new long[PRESS_LOG_SIZE];
        private int head;
        private int size;

        private void add(String key, long tick) {
            int slot = (this.head + this.size) % PRESS_LOG_SIZE;
            if (this.size == PRESS_LOG_SIZE) {
                this.head = (this.head + 1) % PRESS_LOG_SIZE;
            } else {
                this.size++;
            }
            this.keys[slot] = key;
            this.ticks[slot] = tick;
        }

        private void drain(long oldest, List<String> out) {
            for (int i = 0; i < this.size; i++) {
                int slot = (this.head + i) % PRESS_LOG_SIZE;
                if (this.ticks[slot] >= oldest) out.add(this.keys[slot]);
                this.keys[slot] = null;
            }
            this.head = 0;
            this.size = 0;
        }
    }

    private static void reportChange(Entity owner, Collection<String> keys) {
        Set<String> before = serverHeldRaw(owner.getUUID());
        StringBuilder delta = null;
        for (String key : before) {
            if (keys.contains(key)) continue;
            delta = appendDelta(delta, '-', key);
        }
        for (String key : keys) {
            if (before.contains(key)) continue;
            delta = appendDelta(delta, '+', key);
        }
        if (delta != null) dev.overgrown.apoli.dev.DevMode.report(owner, "held keys " + delta);
    }

    private static StringBuilder appendDelta(StringBuilder delta, char sign, String key) {
        if (delta == null) return new StringBuilder().append(sign).append(key);
        return delta.append(' ').append(sign).append(key);
    }

    private static void recordReleases(UUID player, Collection<String> keys, long tick) {
        if (tick == Long.MIN_VALUE) return;
        Set<String> before = SERVER.get(player);
        if (before == null || before.isEmpty()) return;
        Map<String, Long> released = null;
        for (String key : before) {
            if (keys != null && keys.contains(key)) continue;
            if (released == null) released = RELEASED.computeIfAbsent(player, u -> new ConcurrentHashMap<>());
            released.put(key, tick);
        }
        if (released == null) return;
        for (Iterator<Map.Entry<String, Long>> it = released.entrySet().iterator(); it.hasNext(); ) {
            if (tick - it.next().getValue() > MAX_GRACE) it.remove();
        }
    }

    public static void setServerHeld(UUID player, Collection<String> keys) {
        if (keys == null || keys.isEmpty()) {
            SERVER.remove(player);
        } else {
            SERVER.put(player, Set.copyOf(keys));
        }
    }

    public static boolean serverHeld(UUID entity, String key) {
        Set<String> held = SERVER.get(entity);
        if (held != null && held.contains(key)) return true;
        return forcedHeld(entity, key);
    }

    public static boolean serverHeld(UUID entity, String key, int grace, long now) {
        if (serverHeld(entity, key)) return true;
        if (grace <= 0 || now == Long.MIN_VALUE) return false;
        Map<String, Long> released = RELEASED.get(entity);
        if (released == null) return false;
        Long at = released.get(key);
        return at != null && now - at < grace;
    }

    public static Set<String> serverHeldRaw(UUID entity) {
        Set<String> held = SERVER.get(entity);
        return held == null ? Set.of() : held;
    }

    public static Set<String> serverHeldSet(UUID entity) {
        Set<String> held = SERVER.get(entity);
        Map<String, Integer> forced = FORCED.get(entity);
        if (forced == null || forced.isEmpty()) return held == null ? Set.of() : held;
        if (held == null || held.isEmpty()) return Set.copyOf(forced.keySet());
        Set<String> merged = new HashSet<>(held);
        merged.addAll(forced.keySet());
        return merged;
    }

    public static void clearServer(UUID entity) {
        SERVER.remove(entity);
        COLLIDING.remove(entity);
        FORCED.remove(entity);
        RELEASED.remove(entity);
        PRESSES.remove(entity);
    }

    public static void force(UUID entity, String key, int ticks) {
        if (ticks <= 0) {
            release(entity, key);
            return;
        }
        FORCED.computeIfAbsent(entity, u -> new ConcurrentHashMap<>()).merge(key, ticks, Math::max);
    }

    public static void release(UUID entity, String key) {
        Map<String, Integer> keys = FORCED.get(entity);
        if (keys == null) return;
        keys.remove(key);
        if (keys.isEmpty()) FORCED.remove(entity);
    }

    public static Set<String> forcedKeys(UUID entity) {
        if (FORCED.isEmpty()) return Set.of();
        Map<String, Integer> keys = FORCED.get(entity);
        return keys == null || keys.isEmpty() ? Set.of() : keys.keySet();
    }

    public static boolean anyForced() {
        return !FORCED.isEmpty();
    }

    public static boolean forcedHeld(UUID entity, String key) {
        Map<String, Integer> keys = FORCED.get(entity);
        return keys != null && keys.containsKey(key);
    }

    public static void tickForced(MinecraftServer server) {
        if (FORCED.isEmpty()) return;
        List<UUID> expiredIds = null;
        List<String> expiredKeys = null;
        for (Iterator<Map.Entry<UUID, Map<String, Integer>>> outer = FORCED.entrySet().iterator(); outer.hasNext(); ) {
            Map.Entry<UUID, Map<String, Integer>> owner = outer.next();
            Map<String, Integer> keys = owner.getValue();
            for (Iterator<Map.Entry<String, Integer>> inner = keys.entrySet().iterator(); inner.hasNext(); ) {
                Map.Entry<String, Integer> entry = inner.next();
                int left = entry.getValue() - 1;
                if (left > 0) {
                    entry.setValue(left);
                    continue;
                }
                inner.remove();
                if (expiredIds == null) {
                    expiredIds = new ArrayList<>(2);
                    expiredKeys = new ArrayList<>(2);
                }
                expiredIds.add(owner.getKey());
                expiredKeys.add(entry.getKey());
            }
            if (keys.isEmpty()) outer.remove();
        }
        if (expiredIds == null) return;
        for (int i = 0; i < expiredIds.size(); i++) {
            KeyDispatch.releaseExpired(server, expiredIds.get(i), expiredKeys.get(i));
        }
    }

    public static void setClientLookup(ClientLookup lookup) {
        clientLookup = lookup;
    }

    public static boolean clientHeld(Entity entity, String key, int grace) {
        ClientLookup lookup = clientLookup;
        return lookup != null && lookup.isHeld(entity, key, grace);
    }
}
