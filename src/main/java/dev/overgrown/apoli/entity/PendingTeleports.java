package dev.overgrown.apoli.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;

public final class PendingTeleports {
    private PendingTeleports() {}

    public static final int TIMEOUT = 600;
    private static final TicketType<Long> TICKET = TicketType.create("apoli_teleport", Long::compare, TIMEOUT + 20);
    private static final List<Pending> PENDING = new ArrayList<>();
    private static long nextId;

    private record Pending(Entity entity, ServerLevel level, ChunkPos chunk, long id, int expires,
                           Runnable ready, Runnable expired) {}

    public static boolean ready(ServerLevel level, double x, double z) {
        return level.getChunkSource().getChunkNow(Mth.floor(x) >> 4, Mth.floor(z) >> 4) != null;
    }

    public static void await(Entity entity, ServerLevel level, double x, double z, Runnable ready, Runnable expired) {
        ChunkPos chunk = new ChunkPos(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
        long id = nextId++;
        level.getChunkSource().addRegionTicket(TICKET, chunk, 1, id);
        PENDING.add(new Pending(entity, level, chunk, id, level.getServer().getTickCount() + TIMEOUT, ready, expired));
    }

    public static void tick(int now) {
        if (PENDING.isEmpty()) return;
        for (int i = PENDING.size() - 1; i >= 0; i--) {
            Pending pending = PENDING.get(i);
            boolean loaded = pending.level.getChunkSource().getChunkNow(pending.chunk.x, pending.chunk.z) != null;
            if (!loaded && !pending.entity.isRemoved() && now < pending.expires) continue;
            PENDING.remove(i);
            try {
                if (pending.entity.isRemoved()) continue;
                if (loaded) pending.ready.run();
                else pending.expired.run();
            } finally {
                pending.level.getChunkSource().removeRegionTicket(TICKET, pending.chunk, 1, pending.id);
            }
        }
    }

    public static void clear() {
        PENDING.clear();
    }
}
