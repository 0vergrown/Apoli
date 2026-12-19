package dev.overgrown.apoli.entity.disguise;

import com.mojang.authlib.GameProfile;
import dev.overgrown.apoli.data.IdOrTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public final class DisguiseManager {
    private DisguiseManager() {}

    private static final Map<UUID, DisguiseData> DISGUISES = new ConcurrentHashMap<>();

    @Nullable
    private static BiConsumer<Entity, Optional<DisguiseData>> broadcaster;

    public interface ClientView {
        boolean isDisguised(int netId);

        boolean isDisguisedAs(int actorNetId, Entity target);

        @Nullable
        DisguiseData data(int netId);

        @Nullable
        String profileName(UUID uuid);
    }

    @Nullable
    private static ClientView clientView;

    public static void setBroadcaster(BiConsumer<Entity, Optional<DisguiseData>> sender) {
        broadcaster = sender;
    }

    public static void setClientView(ClientView view) {
        clientView = view;
    }

    public static void apply(Entity actor, DisguiseData data, boolean overwrite) {
        if (actor.level().isClientSide) return;
        if (!overwrite && DISGUISES.containsKey(actor.getUUID())) return;
        DISGUISES.put(actor.getUUID(), data);
        if (broadcaster != null) broadcaster.accept(actor, Optional.of(data));
        refreshTabName(actor);
    }

    public static void applyAs(Entity actor, Entity target, boolean overwrite) {
        applyAs(actor, target, overwrite, true);
    }

    public static void applyAs(Entity actor, Entity target, boolean overwrite, boolean changeName) {
        if (actor.level().isClientSide) return;
        if (!overwrite && DISGUISES.containsKey(actor.getUUID())) return;
        Optional<UUID> playerUuid = target instanceof Player ? Optional.of(target.getUUID()) : Optional.empty();
        CompoundTag nbt = new CompoundTag();
        target.saveWithoutId(nbt);
        String name = target.getName().getString();

        Optional<String> disguiseName = changeName
            ? Optional.ofNullable(name.isEmpty() ? null : name)
            : Optional.of("");
        apply(actor, new DisguiseData(
            BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()),
            playerUuid,
            Optional.of(nbt),
            disguiseName
        ), true);
    }

    public static void remove(Entity actor) {
        if (actor.level().isClientSide) return;
        if (DISGUISES.remove(actor.getUUID()) != null && broadcaster != null) {
            broadcaster.accept(actor, Optional.empty());
            refreshTabName(actor);
        }
    }

    private static void refreshTabName(Entity actor) {
        if (actor instanceof net.minecraft.server.level.ServerPlayer player) {
            dev.overgrown.apoli.power.builtin.ModifyLabelRenderPower.refreshTabName(player);
        }
    }

    public static void onPlayerLeave(UUID uuid) {
        DISGUISES.remove(uuid);
    }

    public static boolean isDisguised(@Nullable Entity entity) {
        if (entity == null) return false;
        if (entity.level().isClientSide) {
            if (clientView != null && clientView.isDisguised(entity.getId())) return true;
        } else if (DISGUISES.containsKey(entity.getUUID())) {
            return true;
        }
        return dev.overgrown.apoli.compat.walkers.WalkersBridge.currentShape(entity) != null;
    }

    public static boolean isDisguisedAs(@Nullable Entity actor, @Nullable Entity target) {
        if (actor == null || target == null) return false;
        if (actor.level().isClientSide) {
            if (clientView != null && clientView.isDisguisedAs(actor.getId(), target)) return true;
        } else if (matches(DISGUISES.get(actor.getUUID()), target)) {
            return true;
        }
        net.minecraft.world.entity.LivingEntity shape =
            dev.overgrown.apoli.compat.walkers.WalkersBridge.currentShape(actor);
        return shape != null && shape.getType() == target.getType();
    }

    public static boolean matches(@Nullable DisguiseData data, Entity target) {
        if (data == null) return false;
        if (target instanceof Player && data.playerUuid().isPresent()) {
            return data.playerUuid().get().equals(target.getUUID());
        }
        return data.entityTypeId().equals(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()));
    }

    @Nullable
    public static DisguiseData data(@Nullable Entity entity) {
        if (entity == null) return null;
        if (entity.level().isClientSide) return clientView == null ? null : clientView.data(entity.getId());
        return DISGUISES.get(entity.getUUID());
    }

    public static boolean isDisguisedAs(@Nullable Entity actor, @Nullable IdOrTag<EntityType<?>> type,
                                        @Nullable UUID playerUuid, @Nullable String playerName) {
        if (actor == null) return false;
        DisguiseData data = data(actor);
        if (data != null && matches(actor, data, type, playerUuid, playerName)) return true;
        if (playerUuid != null || playerName != null || type == null) return false;
        LivingEntity shape = dev.overgrown.apoli.compat.walkers.WalkersBridge.currentShape(actor);
        return shape != null && type.matches(shape.getType().builtInRegistryHolder());
    }

    private static boolean matches(Entity actor, DisguiseData data, @Nullable IdOrTag<EntityType<?>> type,
                                   @Nullable UUID playerUuid, @Nullable String playerName) {
        if (type != null) {
            if (type.isTag()) {
                EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(data.entityTypeId()).orElse(null);
                if (entityType == null || !type.matches(entityType.builtInRegistryHolder())) return false;
            } else if (!type.id().equals(data.entityTypeId())) {
                return false;
            }
        }
        if (playerUuid == null && playerName == null) return true;
        if (data.playerUuid().isEmpty()) return false;
        UUID disguisedAs = data.playerUuid().get();
        if (playerUuid != null && !playerUuid.equals(disguisedAs)) return false;
        if (playerName == null) return true;
        String name = profileName(actor, disguisedAs);
        return name != null && name.equalsIgnoreCase(playerName);
    }

    @Nullable
    private static String profileName(Entity actor, UUID uuid) {
        if (actor.level().isClientSide) return clientView == null ? null : clientView.profileName(uuid);
        MinecraftServer server = actor.getServer();
        if (server == null) return null;
        ServerPlayer online = server.getPlayerList().getPlayer(uuid);
        if (online != null) return online.getGameProfile().getName();
        GameProfileCache cache = server.getProfileCache();
        if (cache == null) return null;
        Optional<GameProfile> profile = cache.get(uuid);
        return profile.isPresent() ? profile.get().getName() : null;
    }

    public static Map<UUID, DisguiseData> all() {
        return Collections.unmodifiableMap(DISGUISES);
    }

    @Nullable
    public static DisguiseData get(UUID uuid) {
        return DISGUISES.get(uuid);
    }
}
