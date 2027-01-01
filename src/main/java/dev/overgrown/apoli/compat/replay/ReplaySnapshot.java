package dev.overgrown.apoli.compat.replay;

import dev.overgrown.apoli.client.ApoliClient;
import dev.overgrown.apoli.client.ClientAnswers;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.effects.CustomEffectNetworking.SyncCustomEffectsPayload;
import dev.overgrown.apoli.effects.CustomEffectRegistry;
import dev.overgrown.apoli.entity.possession.Possession;
import dev.overgrown.apoli.network.payload.BackpackStateS2C;
import dev.overgrown.apoli.network.payload.BedlessSleepS2C;
import dev.overgrown.apoli.network.payload.DisguiseUpdateS2C;
import dev.overgrown.apoli.network.payload.GameRulesS2C;
import dev.overgrown.apoli.network.payload.LabelUpdateS2C;
import dev.overgrown.apoli.network.payload.MountOffsetS2C;
import dev.overgrown.apoli.network.payload.PossessionSyncS2C;
import dev.overgrown.apoli.network.payload.PowerInventoryS2C;
import dev.overgrown.apoli.network.payload.ReplaySnapshotS2C;
import dev.overgrown.apoli.network.payload.RopeCreateS2C;
import dev.overgrown.apoli.network.payload.RopeDeleteS2C;
import dev.overgrown.apoli.network.payload.RopeVerletLengthS2C;
import dev.overgrown.apoli.network.payload.ScaleSyncS2C;
import dev.overgrown.apoli.network.payload.SyncAuxValuesS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncEntitySetsS2C;
import dev.overgrown.apoli.network.payload.SyncPowersChunkS2C;
import dev.overgrown.apoli.network.payload.SyncPowersS2C;
import dev.overgrown.apoli.network.payload.SyncResourceTablesS2C;
import dev.overgrown.apoli.network.payload.SyncTrackedEntitySetS2C;
import dev.overgrown.apoli.network.payload.TickRateS2C;
import dev.overgrown.apoli.packassets.AssetNetwork;
import dev.overgrown.apoli.packassets.TextureNetwork;
import dev.overgrown.apoli.scale.Scales;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
public final class ReplaySnapshot {
    private enum Kind {
        POWERS, ASSETS, TEXTURES, RULES,
        ENTITY, AUX, TABLES, SCALE, LABEL, DISGUISE, POSSESSION, MOUNT, SLEEP, BACKPACK, RATE,
        OWN_SET, SET, INVENTORY, ROPE, ROPE_LENGTH
    }

    private static final Kind[] GONE_WITH_ENTITY = {Kind.ENTITY, Kind.AUX, Kind.TABLES, Kind.SCALE, Kind.LABEL};

    private record Key(Kind kind, Object subject, @Nullable Object part) {}

    private static final Map<Key, CustomPacketPayload> LATEST = new LinkedHashMap<>();
    private static int assetParts;

    private ReplaySnapshot() {}

    public static void keep(CustomPacketPayload payload) {
        if (!ModCompat.FLASHBACK || ReplayServers.running()) return;
        switch (payload) {
            case SyncPowersS2C p -> {
                forget(Kind.POWERS);
                put(Kind.POWERS, 0, p);
            }
            case SyncPowersChunkS2C p -> {
                if (p.index() == 0) forget(Kind.POWERS);
                put(Kind.POWERS, p.index(), p);
            }
            case SyncEntityPowersS2C p -> {
                drop(Kind.AUX, p.entityId());
                put(Kind.ENTITY, p.entityId(), p);
            }
            case SyncAuxValuesS2C p -> put(Kind.AUX, p.entityId(), p);
            case SyncResourceTablesS2C p -> putUnless(p.tables().isEmpty(), Kind.TABLES, p.entityId(), p);
            case ScaleSyncS2C p -> put(Kind.SCALE, p.entityId(), p);
            case LabelUpdateS2C p -> putUnless(p.texts().isEmpty(), Kind.LABEL, p.entityId(), p);
            case DisguiseUpdateS2C p -> putUnless(p.data().isEmpty(), Kind.DISGUISE, p.entityId(), p);
            case PossessionSyncS2C p -> putUnless(p.hostId() < 0, Kind.POSSESSION, p.possessorId(), p);
            case MountOffsetS2C p -> putUnless(p.x() == 0.0 && p.y() == 0.0 && p.z() == 0.0,
                Kind.MOUNT, p.passengerId(), p);
            case BedlessSleepS2C p -> putUnless(p.facing() == null, Kind.SLEEP, p.entityId(), p);
            case BackpackStateS2C p -> put(Kind.BACKPACK, p.entityId(), p);
            case TickRateS2C p -> {
                if (p.entityId() < 0) forget(Kind.RATE);
                else putUnless(p.rate() < 0, Kind.RATE, p.entityId(), p);
            }
            case SyncEntitySetsS2C p -> putUnless(p.members().isEmpty(), Kind.OWN_SET, p.powerId(), p);
            case SyncTrackedEntitySetS2C p -> {
                Key key = new Key(Kind.SET, p.owner(), p.powerId());
                if (p.members().isEmpty()) LATEST.remove(key);
                else LATEST.put(key, p);
            }
            case PowerInventoryS2C p -> putUnless(p.contents() == null, Kind.INVENTORY, p.powerId(), p);
            case RopeCreateS2C p -> {
                drop(Kind.ROPE_LENGTH, p.id());
                put(Kind.ROPE, p.id(), p);
            }
            case RopeDeleteS2C p -> {
                drop(Kind.ROPE, p.id());
                drop(Kind.ROPE_LENGTH, p.id());
            }
            case RopeVerletLengthS2C p -> put(Kind.ROPE_LENGTH, p.id(), p);
            case GameRulesS2C p -> put(Kind.RULES, 0, p);
            case AssetNetwork.Manifest p -> {
                if (p.first()) {
                    forget(Kind.ASSETS);
                    assetParts = 0;
                }
                put(Kind.ASSETS, assetParts++, p);
            }
            case TextureNetwork.Manifest p -> put(Kind.TEXTURES, 0, p);
            default -> {}
        }
    }

    private static void put(Kind kind, Object subject, CustomPacketPayload payload) {
        LATEST.put(new Key(kind, subject, null), payload);
    }

    private static void putUnless(boolean empty, Kind kind, Object subject, CustomPacketPayload payload) {
        if (empty) drop(kind, subject);
        else put(kind, subject, payload);
    }

    private static void drop(Kind kind, Object subject) {
        LATEST.remove(new Key(kind, subject, null));
    }

    private static void forget(Kind kind) {
        LATEST.keySet().removeIf(key -> key.kind() == kind);
    }

    public static void entityGone(int entityId) {
        if (LATEST.isEmpty()) return;
        for (Kind kind : GONE_WITH_ENTITY) drop(kind, entityId);
    }

    public static void clear() {
        LATEST.clear();
    }

    public static void write(Consumer<Packet<? super ClientGamePacketListener>> snapshot) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (!CustomEffectRegistry.active().isEmpty()) {
            snapshot.accept(new ClientboundCustomPayloadPacket(SyncCustomEffectsPayload.of(CustomEffectRegistry.active())));
        }
        if (LATEST.isEmpty()) return;
        snapshot.accept(new ClientboundCustomPayloadPacket(new ReplaySnapshotS2C(player.getUUID(), false)));
        for (CustomPacketPayload payload : LATEST.values()) snapshot.accept(new ClientboundCustomPayloadPacket(payload));
        ClientAnswers.forEach(payload -> snapshot.accept(new ClientboundCustomPayloadPacket(payload)));
        snapshot.accept(new ClientboundCustomPayloadPacket(new ReplaySnapshotS2C(player.getUUID(), true)));
    }

    public static void restore(ReplaySnapshotS2C payload) {
        if (!Replays.active()) return;
        if (payload.complete()) {
            ReplayJournal.restored();
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            for (Entity entity : level.entitiesForRendering()) {
                Scales.reset(entity);
                if (Possession.hostOf(entity) == null) continue;
                Possession.unlink(entity);
                entity.refreshDimensions();
            }
        }
        ApoliClient.clearEntityState();
        ReplayProgress.restarted();
        Replays.setRecordedPlayer(payload.player());
    }
}
