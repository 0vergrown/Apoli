package dev.overgrown.apoli.compat.replay;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
public final class Replays {
    private static final String REPLAY_MOD = "com.replaymod.";
    private static final Set<ResourceLocation> FOR_THE_RECORDED_CLIENT = recordedClientOnly();
    private static final Map<ResourceLocation, Consumer<CustomPacketPayload>> RECEIVERS = new HashMap<>();

    private static volatile @Nullable Class<?> replayModConnection;
    private static volatile @Nullable UUID recorded;

    private Replays() {}

    private static Set<ResourceLocation> recordedClientOnly() {
        Set<ResourceLocation> ids = new HashSet<>();
        for (String path : new String[] {"rotation", "set_perspective", "force_key", "radial_menu_open", "gui_state",
            "sync_keybinds", "carried_item", "show_toast", "text_display", "sync_shader", "sync_resolved_powers",
            "block_glows", "pilot_route", "pilot_drive"}) {
            ids.add(Apoli.id(path));
        }
        for (String path : new String[] {"open_choose_screen", "close_choose_screen", "open_swap_screen", "origin_roll"}) {
            ids.add(ResourceLocation.fromNamespaceAndPath("origins", path));
        }
        return Set.copyOf(ids);
    }

    public static boolean active() {
        if (ReplayServers.running()) return true;
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && playedBack(player.connection.getConnection());
    }

    static boolean mayBeReading() {
        return Minecraft.getInstance().player == null || active();
    }

    private static boolean playedBack(Connection connection) {
        Class<?> type = connection.getClass();
        if (type == Connection.class) return false;
        if (type == replayModConnection) return true;
        if (!type.getName().startsWith(REPLAY_MOD)) return false;
        replayModConnection = type;
        return true;
    }

    public static boolean ignores(Connection connection, ResourceLocation payload) {
        return FOR_THE_RECORDED_CLIENT.contains(payload) && (ReplayServers.running() || playedBack(connection));
    }

    @SuppressWarnings("unchecked")
    public static <T extends CustomPacketPayload> void receiver(CustomPacketPayload.Type<T> type, Consumer<T> apply) {
        RECEIVERS.put(type.id(), (Consumer<CustomPacketPayload>) apply);
    }

    public static boolean takes(CustomPacketPayload payload) {
        if (!ReplayServers.running() || !Minecraft.getInstance().isSameThread()) return false;
        Consumer<CustomPacketPayload> receiver = RECEIVERS.get(payload.type().id());
        if (receiver == null) return false;
        receiver.accept(payload);
        return true;
    }

    public static void setRecordedPlayer(@Nullable UUID player) {
        recorded = player;
    }

    public static boolean isOwn(Entity entity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (entity == player) return true;
        if (player == null || !(entity instanceof AbstractClientPlayer) || !active()) return false;
        UUID own = ReplayServers.running() ? recorded : player.getGameProfile().getId();
        return own != null && own.equals(entity.getUUID());
    }

    public static boolean drawsHandsOf(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        return entity == mc.player || entity == mc.getCameraEntity() && active();
    }

    public static AbstractClientPlayer behindCamera(AbstractClientPlayer drawn) {
        Minecraft mc = Minecraft.getInstance();
        if (drawn != mc.player || mc.getCameraEntity() == drawn) return drawn;
        return mc.getCameraEntity() instanceof AbstractClientPlayer watched && active() ? watched : drawn;
    }
}
