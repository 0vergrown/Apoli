package dev.overgrown.apoli.client.light;

import dev.overgrown.apoli.client.ApoliClientConfig;
import dev.overgrown.apoli.client.ClientPowerState;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.builtin.EmissivePower;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class EntityLights {
    private static final int CHANGES_PER_TICK = 6;
    private static final int SHORTEST_WAIT = 2;
    private static final int LONGEST_WAIT = 20;
    private static final double BLOCKS_PER_WAIT_TICK = 8.0;

    private static final ClientPowerState.TypeHolders HOLDERS = ClientPowerState.holders(ApoliIds.EMISSIVE);

    private static final class Source {
        final int entityId;
        long pos;
        int level;
        int chunks;
        long dueAt;

        Source(int entityId) {
            this.entityId = entityId;
        }
    }

    private static final List<Source> SOURCES = new ArrayList<>();
    private static final IntOpenHashSet KNOWN = new IntOpenHashSet();
    private static volatile @Nullable EntityLightLayer layer;
    private static boolean handedOver;
    private static int cursor;
    private static long ticks;

    private EntityLights() {}

    public static void handOver() {
        handedOver = true;
    }

    public static boolean handedOver() {
        return handedOver;
    }

    public static LayerLightEventListener over(LevelLightEngine engine, LayerLightEventListener natural) {
        EntityLightLayer current = layer;
        return current == null || !current.covers(engine) ? natural : current.over(natural);
    }

    public static void blockChanged(LevelLightEngine engine, BlockPos pos) {
        EntityLightLayer current = layer;
        if (current != null && current.covers(engine)) current.blockChanged(pos);
    }

    public static void clear() {
        layer = null;
        SOURCES.clear();
        KNOWN.clear();
    }

    public static void clientTick(Minecraft mc) {
        ClientLevel level = mc.level;
        EntityLightLayer current = layer;
        if (current != null && current.level() != level) {
            clear();
            current = null;
        }
        if (level == null || handedOver) return;
        IntSet holders = ApoliClientConfig.get().entityLight() ? HOLDERS.ids() : IntSets.EMPTY_SET;
        if (current == null) {
            if (holders.isEmpty()) return;
            current = new EntityLightLayer(level);
            layer = current;
        }
        ticks++;
        for (IntIterator ids = holders.iterator(); ids.hasNext(); ) {
            int id = ids.nextInt();
            if (KNOWN.add(id)) SOURCES.add(new Source(id));
        }
        follow(current, level, holders, mc.gameRenderer.getMainCamera().getPosition(),
            (mc.options.getEffectiveRenderDistance() + 1) * 16.0);
        run(current);
        if (SOURCES.isEmpty()) layer = null;
    }

    private static void run(EntityLightLayer current) {
        if (!current.hasWork()) return;
        if (current.disturbed()) {
            for (int i = 0; i < SOURCES.size(); i++) {
                Source source = SOURCES.get(i);
                if (source.level > 0) current.touch(source.pos, source.level);
            }
        }
        current.run();
    }

    private static void follow(EntityLightLayer current, ClientLevel level, IntSet holders, Vec3 eye, double sight) {
        int changes = CHANGES_PER_TICK;
        for (int left = SOURCES.size(); left > 0 && changes > 0; left--) {
            if (cursor >= SOURCES.size()) cursor = 0;
            Source source = SOURCES.get(cursor);
            if (ticks < source.dueAt) {
                cursor++;
                continue;
            }
            if (!holders.contains(source.entityId)) {
                if (source.level > 0) {
                    move(current, source, source.pos, 0);
                    changes--;
                }
                KNOWN.remove(source.entityId);
                SOURCES.remove(cursor);
                continue;
            }
            cursor++;
            Entity entity = level.getEntity(source.entityId);
            double distance = entity == null ? 0.0 : Math.sqrt(entity.distanceToSqr(eye));
            source.dueAt = ticks + (long) Math.min(LONGEST_WAIT, SHORTEST_WAIT + distance / BLOCKS_PER_WAIT_TICK);
            int light = entity == null || distance > sight || entity.isInvisible() || entity.isSpectator()
                ? 0 : EmissivePower.castLuminanceOf(entity);
            long pos = light == 0 ? source.pos
                : BlockPos.asLong(entity.getBlockX(), Mth.floor(entity.getY(0.5)), entity.getBlockZ());
            if (light != source.level || pos != source.pos) {
                move(current, source, pos, light);
                source.chunks = light == 0 ? 0 : current.chunksAround(pos);
                changes--;
            } else if (light > 0) {
                int chunks = current.chunksAround(pos);
                if ((chunks & ~source.chunks) != 0) {
                    move(current, source, pos, 0);
                    run(current);
                    move(current, source, pos, light);
                    changes--;
                }
                source.chunks = chunks;
            }
        }
    }

    private static void move(EntityLightLayer current, Source source, long pos, int level) {
        long oldPos = source.pos;
        int oldLevel = source.level;
        source.pos = pos;
        source.level = level;
        if (oldLevel > 0) {
            current.set(oldPos, brightestAt(oldPos));
            current.touch(oldPos, oldLevel);
            current.release(oldPos);
        }
        if (level > 0) {
            current.hold(pos);
            current.set(pos, brightestAt(pos));
            current.touch(pos, level);
        }
    }

    private static int brightestAt(long pos) {
        int best = 0;
        for (int i = 0; i < SOURCES.size(); i++) {
            Source source = SOURCES.get(i);
            if (source.pos == pos && source.level > best) best = source.level;
        }
        return best;
    }
}
