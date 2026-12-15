package dev.overgrown.apoli.dev;

import dev.overgrown.apoli.compat.FakePlayers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DevMode {

    private static final Set<UUID> ENABLED = new HashSet<>();
    private static final Map<UUID, UUID> BOT_READERS = new HashMap<>();
    private static final Map<Topic, Long> LAST_REPORT = new HashMap<>();
    private static final int MAX_TOPICS = 4096;
    private static volatile boolean any;

    private record Topic(UUID subject, Object topic) {}

    private DevMode() {}

    public static boolean any() {
        return any;
    }

    public static boolean toggle(ServerPlayer player) {
        return toggle(player, null);
    }

    public static boolean toggle(ServerPlayer player, @Nullable ServerPlayer by) {
        boolean enabled = !ENABLED.remove(player.getUUID());
        if (enabled) ENABLED.add(player.getUUID());
        boolean bot = FakePlayers.isBot(player);
        if (bot && enabled && by != null && by != player) BOT_READERS.put(player.getUUID(), by.getUUID());
        else BOT_READERS.remove(player.getUUID());
        any = !ENABLED.isEmpty();
        if (!any) clearThrottles();
        if (!bot) {
            dev.overgrown.apoli.ApoliNetwork.sendDevMode(player,
                new dev.overgrown.apoli.network.payload.DevModeS2C(enabled));
        }
        return enabled;
    }

    public static boolean isEnabled(@Nullable Entity entity) {
        return any && entity != null && ENABLED.contains(entity.getUUID());
    }

    public static @Nullable ServerPlayer reader(ServerPlayer player) {
        UUID reader = BOT_READERS.get(player.getUUID());
        if (reader != null) return player.server.getPlayerList().getPlayer(reader);
        return FakePlayers.isBot(player) ? null : player;
    }

    public static void echoCommand(@Nullable Entity actor, String command) {
        if (!any || !(actor instanceof ServerPlayer player) || !ENABLED.contains(player.getUUID())) return;
        ServerPlayer reader = reader(player);
        if (reader == null) return;
        String prefix = reader == player ? "/" : "[" + player.getName().getString() + "] /";
        reader.sendSystemMessage(Component.literal(prefix + command).withStyle(ChatFormatting.DARK_AQUA));
    }

    public static void report(@Nullable Entity subject, String message) {
        if (!any || subject == null) return;
        if (!(subject.level() instanceof ServerLevel level)) return;
        List<ServerPlayer> watchers = watchers(level);
        if (watchers.isEmpty()) return;
        Component text = Component
            .literal("[apoli] " + subject.getName().getString() + ": " + message)
            .withStyle(ChatFormatting.RED);
        for (int i = 0; i < watchers.size(); i++) {
            watchers.get(i).sendSystemMessage(text);
        }
    }

    public static void reportEvery(@Nullable Entity subject, Object topic, int ticks, String message) {
        if (!any || subject == null) return;
        long now = subject.level().getGameTime();
        Topic key = new Topic(subject.getUUID(), topic);
        Long last = LAST_REPORT.get(key);
        if (last != null && now >= last && now - last < ticks) return;
        if (LAST_REPORT.size() >= MAX_TOPICS) LAST_REPORT.clear();
        LAST_REPORT.put(key, now);
        report(subject, message);
    }

    public static void announce(MinecraftServer server, List<Component> lines) {
        if (!any || lines.isEmpty()) return;
        for (UUID uuid : ENABLED) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || FakePlayers.isBot(player)) continue;
            for (int i = 0; i < lines.size(); i++) {
                player.sendSystemMessage(lines.get(i));
            }
        }
    }

    public static void forget(UUID uuid) {
        BOT_READERS.remove(uuid);
        if (ENABLED.remove(uuid)) any = !ENABLED.isEmpty();
        if (!any) clearThrottles();
    }

    private static void clearThrottles() {
        LAST_REPORT.clear();
        DevParticles.forget();
    }

    public static List<ServerPlayer> watchers(@Nullable ServerLevel level) {
        if (!any || level == null) return List.of();
        MinecraftServer server = level.getServer();
        if (server == null) return List.of();
        List<ServerPlayer> out = null;
        for (UUID uuid : ENABLED) {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || player.level() != level || FakePlayers.isBot(player)) continue;
            if (out == null) out = new ArrayList<>(2);
            out.add(player);
        }
        return out == null ? List.of() : out;
    }
}
