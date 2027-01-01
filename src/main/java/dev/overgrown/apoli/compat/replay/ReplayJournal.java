package dev.overgrown.apoli.compat.replay;

import dev.overgrown.apoli.client.ClientAnswers;
import dev.overgrown.apoli.client.ClientScales;
import dev.overgrown.apoli.client.render.AnimationPlayback;
import dev.overgrown.apoli.client.render.AnimationTriggers;
import dev.overgrown.apoli.client.render.ModelPartAnimator;
import dev.overgrown.apoli.network.payload.HolderAnswersS2C;
import dev.overgrown.apoli.network.payload.ScaleSyncS2C;
import dev.overgrown.apoli.network.payload.SyncAuxValuesS2C;
import dev.overgrown.apoli.network.payload.SyncEntityPowersS2C;
import dev.overgrown.apoli.network.payload.SyncResourceTablesS2C;
import dev.overgrown.apoli.network.payload.TriggerAnimationS2C;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

@Environment(EnvType.CLIENT)
public final class ReplayJournal {
    private static final int RECENT = 20;
    private static final int QUIET = 40;
    private static final int MOST_CHANGES = 600;
    private static final int SMALLEST_LIMIT = 4096;

    private enum Kind {POWERS, VALUES, TABLES, ANSWERS, SCALE, TRIGGER}

    private sealed interface Entry {}

    private record Change(int entityId, Kind kind, Runnable apply) implements Entry {}

    private static final class Passed implements Entry {
        private long ticks;

        private Passed(long ticks) {
            this.ticks = ticks;
        }
    }

    private static final List<Entity> ARRIVED = new ArrayList<>();
    private static ArrayDeque<Entry> entries = new ArrayDeque<>();
    private static int limit = SMALLEST_LIMIT;
    private static long quiet;

    private ReplayJournal() {}

    public static <T extends CustomPacketPayload> void add(T payload, Consumer<T> apply) {
        switch (payload) {
            case SyncEntityPowersS2C p -> add(p.entityId(), Kind.POWERS, () -> apply.accept(payload));
            case SyncAuxValuesS2C p -> add(p.entityId(), Kind.VALUES, () -> apply.accept(payload));
            case SyncResourceTablesS2C p -> add(p.entityId(), Kind.TABLES, () -> apply.accept(payload));
            case ScaleSyncS2C p -> add(p.entityId(), Kind.SCALE, () -> ClientScales.show(p));
            case TriggerAnimationS2C p -> add(p.entityId(), Kind.TRIGGER, () -> AnimationTriggers.repeat(p));
            case HolderAnswersS2C p -> {
                HolderAnswersS2C all = ClientAnswers.all(p.entityId());
                add(p.entityId(), Kind.ANSWERS, () -> ClientAnswers.apply(all));
            }
            default -> {}
        }
    }

    private static void add(int entityId, Kind kind, Runnable apply) {
        if (entries.size() >= limit) {
            shorten(ReplayProgress.LONGEST_EXACT);
            limit = Math.max(SMALLEST_LIMIT, entries.size() * 2);
        }
        entries.addLast(new Change(entityId, kind, apply));
    }

    static void passed(long ticks, boolean jumping) {
        if (entries.peekLast() instanceof Passed passed) passed.ticks += ticks;
        else if (!entries.isEmpty()) entries.addLast(new Passed(ticks));
        quiet = jumping || ticks >= QUIET ? 0L : quiet + ticks;
        if (quiet < QUIET || !ARRIVED.isEmpty()) return;
        quiet = 0L;
        shorten(RECENT);
    }

    static void restored() {
        passed(ReplayProgress.LONG_AGO, true);
    }

    static void clear() {
        entries.clear();
        ARRIVED.clear();
        limit = SMALLEST_LIMIT;
        quiet = 0L;
    }

    private static void shorten(int exact) {
        ArrayDeque<Entry> recent = new ArrayDeque<>();
        ArrayDeque<Entry> before = new ArrayDeque<>();
        LongOpenHashSet found = new LongOpenHashSet();
        long ticks = 0L;
        for (Iterator<Entry> newest = entries.descendingIterator(); newest.hasNext(); ) {
            Entry entry = newest.next();
            if (ticks < exact) {
                recent.addFirst(entry);
                if (entry instanceof Passed passed) ticks += passed.ticks;
            } else if (entry instanceof Change change && change.kind() != Kind.TRIGGER
                && found.add((long) change.entityId() << 3 | change.kind().ordinal())) {
                before.addFirst(change);
            }
        }
        if (!before.isEmpty()) before.addLast(new Passed(ReplayProgress.LONG_AGO));
        before.addAll(recent);
        entries = before;
    }

    public static void arrived(Entity entity) {
        if (ReplayServers.running()) ARRIVED.add(entity);
    }

    static void catchUp() {
        if (ARRIVED.isEmpty()) return;
        for (Entity entity : ARRIVED) {
            if (!entity.isRemoved()) catchUp(entity);
        }
        ARRIVED.clear();
    }

    private static void catchUp(Entity entity) {
        int id = entity.getId();
        int old = -MOST_CHANGES;
        for (Entry entry : entries) {
            if (entry instanceof Change change && change.entityId() == id) old++;
        }
        if (entity instanceof LivingEntity living) ModelPartAnimator.forget(living);
        AnimationPlayback.forget(entity);
        boolean known = false;
        boolean changed = false;
        long waited = 0L;
        for (Entry entry : entries) {
            if (entry instanceof Passed passed) {
                waited += passed.ticks;
                continue;
            }
            Change change = (Change) entry;
            if (change.entityId() != id) continue;
            if (waited > 0L && old <= 0) {
                ReplayProgress.pass(entity, waited, changed);
                changed = false;
            }
            waited = old-- > 0 ? ReplayProgress.LONG_AGO : 0L;
            change.apply().run();
            known = changed = true;
        }
        ReplayProgress.pass(entity, known ? waited - ReplayProgress.behind() : ReplayProgress.LONG_AGO, changed || !known);
        ReplayProgress.settled(entity);
    }
}
