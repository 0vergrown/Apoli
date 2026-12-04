package dev.overgrown.apoli.network;

import com.mojang.serialization.JsonOps;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.network.payload.SyncPowersChunkS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PowerSyncCache {

    private static final int SLICE_BYTES = 512 * 1024;

    private static final int LEGACY_MAX_CHARS = 32767;

    private static final long LEGACY_MAX_BYTES = 1048576 - 1024;

    private static final Set<UUID> DEFERRED = ConcurrentHashMap.newKeySet();

    private static int builtGeneration = -1;
    private static SyncPowersS2C legacyPayload;
    private static List<SyncPowersChunkS2C> chunks = List.of();

    private PowerSyncCache() {}

    public static void broadcast(MinecraftServer server) {
        ensureCurrent();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            try {
                sendTo(p);
            } catch (RuntimeException e) {
                Apoli.LOGGER.error("[Apoli] Couldn't send the power set to {}: {}", p.getName().getString(), e.toString());
            }
        }
    }

    public static void sendTo(ServerPlayer player) {
        if (dev.overgrown.apoli.compat.FakePlayers.isBot(player)) {
            DEFERRED.remove(player.getUUID());
            return;
        }
        ensureCurrent();
        if (ServerPlayNetworking.canSend(player, SyncPowersChunkS2C.CHANNEL)) {
            DEFERRED.remove(player.getUUID());
            sendChunks(player);
        } else if (legacyPayload != null) {
            DEFERRED.remove(player.getUUID());
            sendLegacy(player);
        } else {

            DEFERRED.add(player.getUUID());
        }
    }

    public static void onProtocolEcho(ServerPlayer player) {
        if (!DEFERRED.remove(player.getUUID())) {
            return;
        }
        ensureCurrent();
        if (ServerPlayNetworking.canSend(player, SyncPowersChunkS2C.CHANNEL)) {
            sendChunks(player);
        } else if (legacyPayload != null) {
            sendLegacy(player);
        } else {

            player.connection.disconnect(Component.literal(
                "This server's Apoli power set is too large for your Apoli build. Update Apoli on your client."));
        }
    }

    public static void forget(UUID player) {
        DEFERRED.remove(player);
    }

    private static void sendChunks(ServerPlayer player) {
        for (SyncPowersChunkS2C c : chunks) {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            c.write(buf);
            ServerPlayNetworking.send(player, SyncPowersChunkS2C.CHANNEL, buf);
        }
    }

    private static void sendLegacy(ServerPlayer player) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        legacyPayload.write(buf);
        ServerPlayNetworking.send(player, SyncPowersS2C.CHANNEL, buf);
    }

    private static void ensureCurrent() {
        int gen = ApoliPowers.generation();
        if (gen == builtGeneration) {
            return;
        }
        Map<ResourceLocation, String> raw = new HashMap<>();
        boolean legacyEncodable = true;
        long legacyBytes = 5;
        for (Map.Entry<ResourceLocation, Power> e : ApoliPowers.view().entrySet()) {
            var encoded = Power.CODEC.encodeStart(JsonOps.INSTANCE, e.getValue());
            var json = encoded.result();
            if (json.isEmpty()) {
                Apoli.LOGGER.error("[Apoli] Power {} could not be re-encoded for client sync and will be missing "
                    + "on every client (it still works on the server): {}",
                    e.getKey(), encoded.error().map(err -> err.message()).orElse("unknown error"));
                continue;
            }
            String s = json.get().toString();
            raw.put(e.getKey(), s);
            if (s.length() > LEGACY_MAX_CHARS) {
                legacyEncodable = false;
            }
            legacyBytes += utfBytes(e.getKey().toString()) + utfBytes(s);
        }
        if (legacyBytes > LEGACY_MAX_BYTES) {
            legacyEncodable = false;
        }

        byte[] gz = SyncPowersChunkS2C.encodeBlob(raw);
        int total = (gz.length + SLICE_BYTES - 1) / SLICE_BYTES;
        List<SyncPowersChunkS2C> built = new ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            int from = i * SLICE_BYTES;
            built.add(new SyncPowersChunkS2C(i, total, Arrays.copyOfRange(gz, from, Math.min(gz.length, from + SLICE_BYTES))));
        }
        chunks = List.copyOf(built);
        legacyPayload = legacyEncodable ? new SyncPowersS2C(raw) : null;
        builtGeneration = gen;
        if (!legacyEncodable) {
            Apoli.LOGGER.info("[Apoli] Power sync exceeds the legacy packet format ({} power(s), {} gz slice(s)); "
                + "clients on pre-chunk Apoli builds will be asked to update.", raw.size(), total);
        }
    }

    private static long utfBytes(String s) {
        long bytes = 0;
        for (int i = 0, n = s.length(); i < n; i++) {
            char c = s.charAt(i);
            if (c < 0x80) {
                bytes++;
            } else if (c < 0x800) {
                bytes += 2;
            } else if (Character.isHighSurrogate(c) && i + 1 < n && Character.isLowSurrogate(s.charAt(i + 1))) {
                bytes += 4;
                i++;
            } else {
                bytes += 3;
            }
        }
        return bytes + varIntBytes(bytes);
    }

    private static int varIntBytes(long value) {
        int bytes = 1;
        while ((value >>>= 7) != 0) bytes++;
        return bytes;
    }
}
