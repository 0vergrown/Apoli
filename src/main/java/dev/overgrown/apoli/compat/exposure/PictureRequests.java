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

    private record Request(ServerPlayer renderer, int deadline, Runnable taken, Runnable failed) {}

    public static void expect(ServerPlayer renderer, String id, int timeout, Runnable taken, Runnable failed) {
        expect(renderer, id, timeout, () -> {}, taken, failed);
    }

    public static void expect(ServerPlayer renderer, String id, int timeout, Runnable uploaded, Runnable taken, Runnable failed) {
        MinecraftServer server = renderer.server;
        Request request = new Request(renderer, server.getTickCount() + timeout, taken, failed);
        PENDING.put(id, request);
        ExposureServer.exposureRepository().expect(renderer, id, (player, received) -> server.execute(() -> {
            if (PENDING.get(id) != request) return;
            PENDING.remove(id);
            uploaded.run();
            taken.run();
        }));
    }

    public static void unchanged(ServerPlayer renderer, String id) {
        Request request = PENDING.get(id);
        if (request == null || request.renderer() != renderer) return;
        PENDING.remove(id);
        request.taken().run();
    }

    public static int count() {
        return PENDING.size();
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
