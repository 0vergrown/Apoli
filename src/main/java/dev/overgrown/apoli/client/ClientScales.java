package dev.overgrown.apoli.client;

import dev.overgrown.apoli.compat.replay.ReplayProgress;
import dev.overgrown.apoli.network.payload.ScaleSyncS2C;
import dev.overgrown.apoli.scale.ScaleSync;
import dev.overgrown.apoli.scale.Scales;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ClientScales {
    private record Latest(byte[] data, long at) {}

    private static final Int2ObjectOpenHashMap<Latest> LATEST = new Int2ObjectOpenHashMap<>();

    private ClientScales() {}

    public static void receive(ScaleSyncS2C payload) {
        ReplayProgress.changes(payload.entityId());
        ClientLevel level = Minecraft.getInstance().level;
        LATEST.put(payload.entityId(), new Latest(payload.data(), level == null ? 0L : ReplayProgress.clock(level)));
        show(payload);
    }

    public static void show(ScaleSyncS2C payload) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(payload.entityId());
        if (entity != null) ScaleSync.decode(entity, payload.data());
    }

    public static void onLoad(Entity entity) {
        ReplayProgress.changes(entity.getId());
        if (LATEST.isEmpty()) return;
        Latest latest = LATEST.get(entity.getId());
        if (latest == null) return;
        ScaleSync.decode(entity, latest.data());
        if (entity.level() instanceof ClientLevel level) Scales.advance(entity, ReplayProgress.clock(level) - latest.at());
    }

    public static void forget(int entityId) {
        LATEST.remove(entityId);
    }

    public static void clear() {
        LATEST.clear();
    }
}
