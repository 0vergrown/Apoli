package dev.overgrown.apoli.compat.replay;

import dev.overgrown.apoli.client.particle.AnchoredParticleClient;
import dev.overgrown.apoli.client.render.AnimationPlayback;
import dev.overgrown.apoli.client.render.ModelPartAnimator;
import dev.overgrown.apoli.client.rope.RopeClientManager;
import dev.overgrown.apoli.scale.Scales;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

@Environment(EnvType.CLIENT)
public final class ReplayProgress {
    static final int LONG_AGO = 6000;
    static final int LONGEST_EXACT = 1200;
    private static final int MOST_DRIFT = 5;
    private static final int SAMPLES = 20;
    private static final int SAMPLES_WITHOUT_MARKS = 2;

    private static final IntOpenHashSet CHANGED = new IntOpenHashSet();
    private static final Int2LongOpenHashMap SEEN = new Int2LongOpenHashMap();

    private static @Nullable ClientLevel level;
    private static boolean marked;
    private static boolean exact;
    private static boolean jumping;
    private static boolean skipped;
    private static long due;
    private static long shown;
    private static long seen;
    private static int ahead;
    private static int samples;
    private static long least;
    private static long most;

    private ReplayProgress() {}

    public static void at(long tick, int ticksAhead, boolean still) {
        if (!follows(Minecraft.getInstance(), tick)) return;
        if (!marked) {
            marked = true;
            begin(tick);
        }
        reach(tick, ticksAhead, still || paused());
    }

    public static void time(ClientLevel in, long gameTime) {
        if (marked || gameTime == in.getGameTime() + 1L) return;
        Minecraft mc = Minecraft.getInstance();
        if (in == mc.level && follows(mc, gameTime)) reach(gameTime, 0, paused());
    }

    public static void changes(int entityId) {
        if (level == null || !follows(Minecraft.getInstance(), due)) return;
        if (jumping && ahead <= LONGEST_EXACT) catchUp(due);
        CHANGED.add(entityId);
    }

    public static boolean rushing() {
        return ahead > MOST_DRIFT;
    }

    public static long clock(ClientLevel in) {
        return marked && in == level ? due : in.getGameTime();
    }

    public static void tick(Minecraft mc) {
        if (!follows(mc, marked || mc.level == null ? due : mc.level.getGameTime())) return;
        catchUp(due - 1L);
        jumping = false;
        ReplayJournal.catchUp();
        if (!mc.level.tickRateManager().runsNormally()) return;
        shown++;
        exact = false;
        if (!marked) {
            due++;
            ReplayJournal.passed(1L, false);
        }
        if (skipped) {
            skipped = false;
            RopeClientManager.settle();
        }
        AnchoredParticleClient.tickUndrawn();
        for (Entity entity : level.entitiesForRendering()) look(entity, unseen(entity.getId()));
        follow(0);
        CHANGED.clear();
        SEEN.clear();
        seen = shown;
    }

    public static void restarted() {
        AnimationPlayback.clear();
        ReplayJournal.clear();
        ClientLevel in = Minecraft.getInstance().level;
        if (in == null) return;
        for (Entity entity : in.entitiesForRendering()) ReplayJournal.arrived(entity);
    }

    static long behind() {
        return due - shown;
    }

    static void settled(Entity entity) {
        CHANGED.add(entity.getId());
    }

    static void pass(Entity entity, long ticks, boolean changed) {
        int left = (int) Math.min(ticks, LONG_AGO);
        if (changed && left > 0) {
            skip(entity, 1);
            note(entity);
            left--;
        }
        if (left > 0) skip(entity, left);
    }

    private static void skip(Entity entity, int ticks) {
        age(entity, ticks);
        AnimationPlayback.skip(entity, ticks);
    }

    private static boolean follows(Minecraft mc, long tick) {
        if (mc.level == null || !Replays.active()) {
            if (level != null) leave();
            return false;
        }
        if (level != mc.level) {
            level = mc.level;
            begin(tick);
        }
        return true;
    }

    private static void leave() {
        level = null;
        marked = false;
        ahead = 0;
        CHANGED.clear();
        SEEN.clear();
        ReplayJournal.clear();
    }

    private static void begin(long tick) {
        due = tick;
        shown = tick - 1L;
        seen = shown;
        exact = false;
        jumping = false;
        samples = 0;
        SEEN.clear();
    }

    private static void reach(long tick, int ticksAhead, boolean still) {
        if (tick < due - MOST_DRIFT) begin(tick);
        else if (tick > due) ReplayJournal.passed(tick - due, ticksAhead > 0);
        if (tick > due && level.tickRateManager().isFrozen() && !ReplayServers.running()) {
            shown += tick - due;
            seen += tick - due;
        }
        due = tick;
        ahead = ticksAhead;
        long missing = missing();
        if (ticksAhead > MOST_DRIFT || missing > MOST_DRIFT) jumping = true;
        if (still || jumping) {
            exact = true;
            samples = 0;
        } else {
            sample(missing);
        }
    }

    private static void sample(long missing) {
        least = samples == 0 ? missing : Math.min(least, missing);
        most = samples == 0 ? missing : Math.max(most, missing);
        if (++samples < (marked ? SAMPLES : SAMPLES_WITHOUT_MARKS)) return;
        samples = 0;
        if (least > 0L) {
            exact = true;
        } else if (most < -1L) {
            shown += most;
            seen += most;
        }
    }

    private static boolean paused() {
        return ReplayServers.running() && level.tickRateManager().isFrozen();
    }

    private static long missing() {
        return due - 1L - shown;
    }

    private static void catchUp(long tick) {
        if (!exact || tick <= shown) return;
        if (!CHANGED.isEmpty()) {
            pass(1L);
            for (IntIterator ids = CHANGED.iterator(); ids.hasNext(); ) {
                int id = ids.nextInt();
                Entity entity = level.getEntity(id);
                if (entity == null) continue;
                note(entity);
                SEEN.put(id, shown);
            }
            CHANGED.clear();
        }
        if (tick > shown) pass(tick - shown);
        AnchoredParticleClient.forget();
        skipped = true;
    }

    private static void pass(long ticks) {
        int most = (int) Math.min(ticks, LONG_AGO);
        for (Entity entity : level.entitiesForRendering()) age(entity, most);
        AnimationPlayback.skip(most);
        shown += ticks;
    }

    private static int unseen(int entityId) {
        if (CHANGED.contains(entityId)) return 0;
        return (int) Math.min(LONG_AGO, (shown - 1L - SEEN.getOrDefault(entityId, seen)) / 2L);
    }

    private static void age(Entity entity, int ticks) {
        Scales.advance(entity, ticks);
        if (entity instanceof LivingEntity living) ModelPartAnimator.skip(living, ticks);
    }

    static void note(Entity entity) {
        if (entity instanceof LivingEntity living) ModelPartAnimator.skip(living, 0);
        look(entity, 0);
    }

    private static void look(Entity entity, int unseen) {
        follow(unseen);
        if (entity instanceof LivingEntity living) ModelPartAnimator.update(living);
        AnimationPlayback.look(entity);
    }

    private static void follow(int unseen) {
        ModelPartAnimator.follow(unseen);
        AnimationPlayback.follow(unseen);
    }
}
