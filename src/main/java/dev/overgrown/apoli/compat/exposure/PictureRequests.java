package dev.overgrown.apoli.compat.exposure;

import io.github.mortuusars.exposure.ExposureServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PictureRequests {
    private static final Map<String, Request> PENDING = new LinkedHashMap<>();

    private PictureRequests() {}

    private record Request(int deadline, Runnable failed) {}

    public static void expect(ServerPlayer renderer, String id, int timeout, Runnable taken, Runnable failed) {
        MinecraftServer server = renderer.server;
        PENDING.put(id, new Request(server.getTickCount() + timeout, failed));
        ExposureServer.exposureRepository().expect(renderer, id, (player, received) -> server.execute(() -> {
            if (PENDING.remove(id) != null) taken.run();
        }));
    }

    public static boolean waitsFor(String id) {
        return PENDING.containsKey(id);
    }

    public static void tick(MinecraftServer server) {
        PictureUpdates.tick(server);
        if (PENDING.isEmpty()) return;
        List<Runnable> failed = new ArrayList<>();
        PENDING.values().removeIf(request -> {
            if (server.getTickCount() < request.deadline()) return false;
            failed.add(request.failed());
            return true;
        });
        failed.forEach(Runnable::run);
    }

    public static void clear() {
        PENDING.clear();
        PictureUpdates.clear();
    }
}
