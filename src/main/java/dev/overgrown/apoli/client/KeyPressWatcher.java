package dev.overgrown.apoli.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.Minecraft;
import com.google.gson.JsonParser;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import dev.overgrown.apoli.data.Key;
import dev.overgrown.apoli.keybind.HeldKeys;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public final class KeyPressWatcher {
    private static volatile Set<String> watched = Set.of();
    private static volatile boolean watchCollision;
    private static volatile Set<String> heldSnapshot = Set.of();
    private static final Set<String> UNCONFIRMED = new HashSet<>();
    private static final Map<String, Long> RELEASED = new HashMap<>();
    private static final Object2IntOpenHashMap<String> LAST_RELEASES = new Object2IntOpenHashMap<>();
    private static Set<String> lastSent = Set.of();
    private static long tickCount;
    private static Consumer<List<String>> sender = keys -> {};

    static {
        LAST_RELEASES.defaultReturnValue(-1);
    }

    private KeyPressWatcher() {}

    public static void setSender(Consumer<List<String>> next) {
        sender = next;
    }

    public static void reset() {
        watched = Set.of();
        watchCollision = false;
        heldSnapshot = Set.of();
        UNCONFIRMED.clear();
        RELEASED.clear();
        LAST_RELEASES.clear();
        lastSent = Set.of();
        tickCount = 0;
    }

    public static boolean isLocalHeld(String key, int grace) {
        if (heldSnapshot.contains(key)) return true;
        if (grace <= 0) return false;
        Long at = RELEASED.get(key);
        return at != null && tickCount - at < grace;
    }

    public static void rebuild(Map<ResourceLocation, String> rawPowers) {
        Set<String> next = new HashSet<>();
        for (String json : rawPowers.values()) {
            try {
                collect(new Dynamic<>(JsonOps.INSTANCE, JsonParser.parseString(json)), next);
            } catch (RuntimeException ignored) {
            }
        }
        watchCollision = next.remove(HeldKeys.HORIZONTAL_COLLISION);
        watched = Set.copyOf(next);
    }

    public static void tick() {
        tickCount++;
        Set<String> keys = watched;
        boolean colliding = watchCollision && collidingNow();
        if (keys.isEmpty() && !colliding) {
            if (!heldSnapshot.isEmpty()) heldSnapshot = Set.of();
            UNCONFIRMED.clear();
            LAST_RELEASES.clear();
            if (!lastSent.isEmpty()) {
                lastSent = Set.of();
                sender.accept(List.of());
            }
            return;
        }
        Set<String> previous = heldSnapshot;
        Set<String> sent = lastSent;
        Set<String> held = new HashSet<>();
        Set<String> raw = new HashSet<>();
        List<String> repressed = null;
        for (String key : keys) {
            KeyMapping mapping = ApoliKeyMappings.resolve(key);
            boolean down = mapping != null && ApoliKeyMappings.isDown(mapping);
            int releases = mapping == null ? 0 : ApoliKeyMappings.releases(mapping);
            int before = LAST_RELEASES.put(key, releases);
            if (down) {
                raw.add(key);
                UNCONFIRMED.remove(key);
                held.add(key);
                if (before >= 0 && before != releases && sent.contains(key)) {
                    if (repressed == null) repressed = new ArrayList<>(2);
                    repressed.add(key);
                }
            } else if (previous.contains(key) && UNCONFIRMED.add(key)) {
                held.add(key);
            }
        }
        if (colliding) raw.add(HeldKeys.HORIZONTAL_COLLISION);
        UNCONFIRMED.retainAll(held);
        for (String key : previous) {
            if (!held.contains(key)) RELEASED.put(key, tickCount);
        }
        pruneReleased();
        heldSnapshot = held;
        if (repressed != null) {
            List<String> gap = new ArrayList<>(raw);
            gap.removeAll(repressed);
            sender.accept(gap);
            sent = Set.copyOf(gap);
        }
        if (!raw.equals(sent)) {
            sender.accept(new ArrayList<>(raw));
        }
        lastSent = raw;
    }

    private static boolean collidingNow() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.horizontalCollision;
    }

    private static void pruneReleased() {
        if (RELEASED.isEmpty()) return;
        for (Iterator<Map.Entry<String, Long>> it = RELEASED.entrySet().iterator(); it.hasNext(); ) {
            if (tickCount - it.next().getValue() > HeldKeys.MAX_GRACE) it.remove();
        }
    }

    private static <T> void collect(Dynamic<T> data, Set<String> out) {
        Map<Dynamic<T>, Dynamic<T>> fields = data.getMapValues().result().orElse(null);
        if (fields != null) {
            String type = data.get("type").asString().result().orElse(null);
            if (type != null) {
                if (isKeyPressedType(type)) {
                    out.add(extractKey(data));
                } else if (isKeySequenceType(type)) {
                    collectSequenceKeys(data, out);
                } else if (isCollisionType(type)) {
                    out.add(HeldKeys.HORIZONTAL_COLLISION);
                }
            }
            for (Dynamic<T> value : fields.values()) collect(value, out);
            return;
        }
        data.asStreamOpt().result().ifPresent(stream -> stream.forEach(child -> collect(child, out)));
    }

    private static boolean isKeyPressedType(String type) {
        ResourceLocation id = ResourceLocation.tryParse(type);
        String path = id != null ? id.getPath() : type;
        return path.equals("key_pressed") || path.equals("key_held") || path.equals("held_key");
    }

    private static boolean isCollisionType(String type) {
        ResourceLocation id = ResourceLocation.tryParse(type);
        String path = id != null ? id.getPath() : type;
        return path.equals("collided_horizontally");
    }

    private static boolean isKeySequenceType(String type) {
        ResourceLocation id = ResourceLocation.tryParse(type);
        String path = id != null ? id.getPath() : type;
        return path.equals("action_on_key_sequence");
    }

    private static <T> void collectSequenceKeys(Dynamic<T> power, Set<String> out) {
        collectKeyList(power.get("keys"), out);
        collectKeyList(power.get("key_sequence"), out);
    }

    private static <T> void collectKeyList(com.mojang.serialization.OptionalDynamic<T> field, Set<String> out) {
        field.result().ifPresent(list -> list.asStreamOpt().result().ifPresent(stream -> stream.forEach(entry -> {
            String direct = entry.asString().result().orElse(null);
            if (direct != null) {
                out.add(direct);
                return;
            }
            Dynamic<T> key = entry.get("key").result().orElse(null);
            if (key == null) return;
            String plain = key.asString().result().orElse(null);
            if (plain != null) {
                out.add(plain);
                return;
            }
            key.get("key").asString().result().ifPresent(out::add);
        })));
    }

    private static <T> String extractKey(Dynamic<T> condition) {
        Dynamic<T> key = condition.get("key").result().orElse(null);
        if (key == null) return Key.PRIMARY_ACTIVE;
        String direct = key.asString().result().orElse(null);
        if (direct != null) return direct;
        return key.get("key").asString().result().orElse(Key.PRIMARY_ACTIVE);
    }
}
