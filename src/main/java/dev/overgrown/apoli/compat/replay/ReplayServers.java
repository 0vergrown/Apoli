package dev.overgrown.apoli.compat.replay;

import dev.overgrown.apoli.network.payload.ReplayTickS2C;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;

public final class ReplayServers {
    private static final String FLASHBACK = "com.moulberry.flashback.playback.ReplayServer";
    private static final String OWN_PAYLOADS = "dev.overgrown.";

    private static volatile boolean running;

    private ReplayServers() {}

    public static void starting(MinecraftServer server) {
        running = false;
        for (Class<?> type = server.getClass(); type != null; type = type.getSuperclass()) {
            if (type.getName().equals(FLASHBACK)) running = true;
        }
    }

    public static void stopped() {
        running = false;
    }

    public static boolean running() {
        return running;
    }

    public static boolean withholds(CustomPacketPayload payload, Object viewer) {
        if (payload instanceof RecordedPayload recorded) return recorded.apoli$repeatsFor(viewer);
        return !(payload instanceof ReplayTickS2C) && payload.getClass().getName().startsWith(OWN_PAYLOADS);
    }
}
