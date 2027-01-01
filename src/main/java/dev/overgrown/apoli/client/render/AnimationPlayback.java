package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.client.CustomProjectileRenderer;
import dev.overgrown.apoli.client.model.BedrockAnimation;
import dev.overgrown.apoli.data.ModelAnimation;
import dev.overgrown.apoli.entity.CustomProjectileEntity;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower;
import dev.overgrown.apoli.power.builtin.CustomModelRenderPower.GeometryRender;
import dev.overgrown.apoli.power.builtin.ModifyPlayerModelPower;
import dev.overgrown.apoli.sound.Sounds;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Optional;

public final class AnimationPlayback {

    private static final int SWEEP_INTERVAL = 200;
    private static final int SOUND_GAP = 10;
    private static final int STALE = Integer.MIN_VALUE;
    private static final float TICKS_PER_SECOND = 20.0F;
    private static final float SHORTEST_ROUND = 1.0F;
    private static final int LONGEST_GAP = 1200;

    private static final Int2ObjectOpenHashMap<Tracks> ENTITIES = new Int2ObjectOpenHashMap<>();
    private static final AnimationPose SHOWN = new AnimationPose();
    private static final AnimationPose NEXT = new AnimationPose();
    private static WeakReference<ClientLevel> level = new WeakReference<>(null);
    private static long now;
    private static long nextSweep;
    private static int unseen;
    private static boolean looked;

    private AnimationPlayback() {}

    public static void beginRender(Entity entity) {
        if (looked || ENTITIES.isEmpty()) return;
        Tracks tracks = ENTITIES.get(entity.getId());
        if (tracks != null) tracks.renders++;
    }

    public static void release(Entity entity, ResourceLocation model) {
        if (ENTITIES.isEmpty()) return;
        Tracks tracks = ENTITIES.get(entity.getId());
        if (tracks == null) return;
        tracks.dropAll(model);
    }

    public static void trigger(Entity entity, int tick, @Nullable String name, @Nullable String controller,
                               @Nullable List<ModelAnimation> only, boolean stop) {
        maintain();
        tracksOf(entity).add(name, controller, only, stop, tick);
    }

    @Nullable
    public static Track resolve(Entity entity, ResourceLocation model, ModelAnimation animations) {
        maintain();
        Tracks tracks = tracksOf(entity);
        List<ModelAnimation.Controller> controllers = animations.controllers();
        Track first = null;
        Track last = null;
        for (int i = 0; i < controllers.size(); i++) {
            Track track = tracks.track(model, animations, i);
            if (!track.update(entity, tracks, controllers.get(i))) continue;
            track.next = null;
            if (last == null) {
                first = track;
            } else {
                last.next = track;
            }
            last = track;
        }
        return first;
    }

    public static float elapsedSince(int startTick, int tickCount, float partialTick, float speed) {
        return ((tickCount - startTick) + partialTick) / TICKS_PER_SECOND * speed;
    }

    public static void clear() {
        ENTITIES.clear();
    }

    public static void follow(int unseen) {
        AnimationPlayback.unseen = unseen;
    }

    public static void forget(Entity entity) {
        ENTITIES.remove(entity.getId());
    }

    public static void skip(Entity entity, int ticks) {
        Tracks tracks = ENTITIES.get(entity.getId());
        if (tracks != null) tracks.age(ticks);
    }

    public static void skip(int ticks) {
        for (Tracks tracks : ENTITIES.values()) tracks.age(ticks);
    }

    public static void look(Entity entity) {
        List<GeometryRender> geometry = entity instanceof CustomProjectileEntity projectile
            ? CustomProjectileRenderer.resolveGeometry(projectile)
            : CustomModelRenderPower.collectGeometry(entity);
        ModelAnimation body = ModifyPlayerModelPower.firstActiveAnimations(entity);
        if (geometry.isEmpty() && body == null && !ENTITIES.containsKey(entity.getId())) return;
        maintain();
        looked = true;
        Tracks tracks = tracksOf(entity);
        tracks.keepUp(entity);
        tracks.renders++;
        for (int i = 0; i < geometry.size(); i++) AnimationPlayer.track(entity, geometry.get(i));
        if (body == null) tracks.dropAll(ModifyPlayerModelPower.CANONICAL);
        else resolve(entity, ModifyPlayerModelPower.CANONICAL, body);
    }

    private static Tracks tracksOf(Entity entity) {
        Tracks tracks = ENTITIES.get(entity.getId());
        if (tracks == null) {
            tracks = new Tracks();
            ENTITIES.put(entity.getId(), tracks);
        }
        tracks.used = now;
        return tracks;
    }

    private static void maintain() {
        ClientLevel current = Minecraft.getInstance().level;
        if (current != level.get()) {
            looked = false;
            ENTITIES.clear();
            level = new WeakReference<>(current);
            nextSweep = 0L;
            return;
        }
        if (current == null) return;
        now = current.getGameTime();
        if (ENTITIES.isEmpty()) return;
        if (now < nextSweep && nextSweep - now <= SWEEP_INTERVAL) return;
        nextSweep = now + SWEEP_INTERVAL;
        ObjectIterator<Int2ObjectMap.Entry<Tracks>> iterator = ENTITIES.int2ObjectEntrySet().fastIterator();
        while (iterator.hasNext()) {
            Int2ObjectMap.Entry<Tracks> entry = iterator.next();
            if (Math.abs(now - entry.getValue().used) >= SWEEP_INTERVAL && current.getEntity(entry.getIntKey()) == null) {
                iterator.remove();
            }
        }
    }

    public static final class Track {
        private final ResourceLocation model;
        private final int controller;
        private final boolean vanillaModel;
        private ModelAnimation animations;
        private int index = -1;
        @Nullable
        private ModelAnimation.Entry entry;
        private int startTick;
        private float startOffset;
        private int stage;
        private float round;
        @Nullable
        private AnimationPose.Blend blend;
        private boolean finished;
        private boolean triggered;
        private boolean unchosen;
        private boolean dropped = true;
        private int seen;
        private int heard;
        @Nullable
        private Track next;
        @Nullable
        private BedrockAnimation clip;
        private float clipTicks;
        private int clipEpoch = STALE;
        @Nullable
        private BedrockAnimation shownClip;
        private float shownTime;
        @Nullable
        private AnimationPose.Blend shownBlend;
        private float soundTime = -1.0F;
        private int soundTick;

        private Track(ResourceLocation model, ModelAnimation animations, int controller) {
            this.model = model;
            this.vanillaModel = model.equals(ModifyPlayerModelPower.CANONICAL);
            this.animations = animations;
            this.controller = controller;
        }

        @Nullable
        public ModelAnimation.Entry entry() {
            return this.entry;
        }

        public int startTick() {
            return this.startTick;
        }

        public boolean finished() {
            return this.finished;
        }

        public boolean additive() {
            return this.entry != null && this.entry.additive();
        }

        @Nullable
        public Track next() {
            return this.next;
        }

        @Nullable
        BedrockAnimation shownClip() {
            return this.shownClip;
        }

        float shownTime() {
            return this.shownTime;
        }

        boolean advance(Entity entity, float partialTick) {
            settle(entity, partialTick);
            float age = age(entity, partialTick);
            if (this.blend != null) {
                if (age < this.blend.ticks()) {
                    this.shownClip = null;
                    this.shownBlend = this.blend;
                    this.shownTime = age / this.blend.ticks();
                    return true;
                }
                age -= this.blend.ticks();
            }
            BedrockAnimation clip = this.finished ? null : clip();
            this.shownClip = clip;
            this.shownBlend = null;
            if (clip == null) return false;
            this.shownTime = time(clip, age / TICKS_PER_SECOND * this.entry.speed());
            playSounds(entity, clip, this.shownTime);
            return true;
        }

        public void tickSounds(Entity entity) {
            BedrockAnimation clip = this.finished ? null : clip();
            if (clip == null || clip.sounds().length == 0) return;
            playSounds(entity, clip, time(clip, age(entity, 0.0F) / TICKS_PER_SECOND * this.entry.speed()));
        }

        public void settle(Entity entity, float partialTick) {
            while (this.entry != null && !this.finished) {
                float age = age(entity, partialTick);
                BedrockAnimation clip = clip();
                float span = this.blend == null ? this.clipTicks : this.blend.ticks() + this.clipTicks;
                if (age < span || age == span && clip != null) return;
                if (clip != null) {
                    this.shownClip = clip;
                    this.shownBlend = null;
                    this.shownTime = clip.length();
                }
                float end = this.startOffset + span;
                this.startTick += (int) end;
                this.startOffset = end - (int) end;
                this.round += span;
                this.stage++;
                if (this.stage == this.entry.sequence().size() && repeats() && this.round >= SHORTEST_ROUND) {
                    this.stage = 0;
                    this.round = 0.0F;
                    if (entity.tickCount - this.startTick > LONGEST_GAP) this.startTick = entity.tickCount;
                }
                this.clipEpoch = STALE;
                this.soundTime = -1.0F;
                this.finished = this.stage >= this.entry.sequence().size();
                if (this.finished && !this.vanillaModel && !this.triggered && !this.unchosen && this.entry.sequence().isEmpty()) {
                    AnimationPlayer.warnFinished(this.entry);
                }
                enter(entity, this.entry.transition());
            }
        }

        private boolean update(Entity entity, Tracks tracks, ModelAnimation.Controller controller) {
            boolean fresh = this.dropped || entity.tickCount < this.startTick || this.seen < tracks.renders - 1;
            this.seen = tracks.renders;
            if (fresh) reset();
            if (this.heard != tracks.serial) listen(entity, tracks, controller);
            if (this.triggered) {
                settle(entity, 0.0F);
                if (!this.finished) return true;
                this.triggered = false;
                if (fresh) reset();
            }
            int chosen = controller.select(entity);
            if (chosen >= 0 && chosen == this.index && controller.entries().get(chosen) == this.entry) {
                if (this.unchosen) begin(entity, this.entry, chosen, this.entry.transition());
                return true;
            }
            if (this.entry != null && finishing(entity, chosen)) {
                this.unchosen = true;
                return true;
            }
            if (chosen >= 0) {
                ModelAnimation.Entry next = controller.entries().get(chosen);
                begin(entity, next, chosen, fresh ? 0.0F : next.transition());
                return true;
            }
            if (this.entry != null) begin(entity, null, -1, this.entry.transition());
            if (this.blend != null && age(entity, 0.0F) < this.blend.ticks()) return true;
            this.shownClip = null;
            this.shownBlend = null;
            return false;
        }

        private void listen(Entity entity, Tracks tracks, ModelAnimation.Controller controller) {
            int from = Math.max(this.heard, tracks.serial - Tracks.REMEMBERED) + 1;
            this.heard = tracks.serial;
            if (!controller.hasTriggers()) return;
            for (int serial = from; serial <= tracks.serial; serial++) {
                Trigger trigger = tracks.triggers[serial % Tracks.REMEMBERED];
                if (trigger != null && trigger.reaches(this.animations, controller)) react(entity, trigger, controller);
            }
        }

        private void react(Entity entity, Trigger trigger, ModelAnimation.Controller controller) {
            if (trigger.stop) {
                if (this.triggered && (trigger.name == null || trigger.name.equals(this.entry.trigger().orElse(null)))) {
                    this.triggered = false;
                }
                return;
            }
            int index = controller.triggered(trigger.name, entity);
            if (index < 0) return;
            ModelAnimation.Entry next = controller.entries().get(index);
            if (next.sequence().isEmpty() && AnimationPlayer.animation(next) == null) return;
            start(entity, next, index, trigger.tick, next.transition());
            this.triggered = true;
        }

        private void begin(Entity entity, @Nullable ModelAnimation.Entry next, int index, float transition) {
            start(entity, next, index, entity.tickCount - unseen, transition);
            if (unseen <= SOUND_GAP) return;
            this.soundTime = 0.0F;
            this.soundTick = this.startTick;
        }

        private void start(Entity entity, @Nullable ModelAnimation.Entry next, int index, int tick, float transition) {
            this.entry = next;
            this.index = index;
            this.startTick = tick;
            this.startOffset = transition > 0.0F && tick == entity.tickCount ? AnimationPlayer.partialTick() : 0.0F;
            this.stage = 0;
            this.round = 0.0F;
            this.clipEpoch = STALE;
            this.finished = false;
            this.triggered = false;
            this.unchosen = false;
            this.soundTime = -1.0F;
            enter(entity, transition);
        }

        private void enter(Entity entity, float transition) {
            ModelAnimation.Stage stage = this.finished ? null : stage(this.stage);
            boolean waits = stage != null && stage.name().isEmpty();
            if (!waits && transition <= 0.0F) {
                this.blend = null;
                return;
            }
            show(SHOWN, entity);
            if (waits) {
                this.blend = AnimationPose.Blend.hold(SHOWN, stage.pause());
                return;
            }
            BedrockAnimation clip = this.finished ? null : clip();
            if (clip == null) {
                NEXT.clear();
            } else {
                NEXT.sample(clip, 0.0F, entity);
            }
            this.blend = AnimationPose.Blend.between(SHOWN, NEXT, transition);
        }

        void show(AnimationPose pose, Entity entity) {
            if (this.shownClip != null) {
                pose.sample(this.shownClip, this.shownTime, entity);
            } else if (this.shownBlend != null) {
                pose.blend(this.shownBlend, this.shownTime);
            } else {
                pose.clear();
            }
        }

        private void reset() {
            this.entry = null;
            this.index = -1;
            this.blend = null;
            this.finished = false;
            this.triggered = false;
            this.unchosen = false;
            this.dropped = false;
            this.shownClip = null;
            this.shownBlend = null;
            this.clipEpoch = STALE;
        }

        private boolean finishing(Entity entity, int chosen) {
            if (this.finished || this.entry.trigger().isPresent() || chosen >= 0 && chosen < this.index || !ends()) return false;
            settle(entity, 0.0F);
            return !this.finished;
        }

        private boolean ends() {
            int stages = this.entry.sequence().size();
            if (stages == 0) return ends(clip(), 0);
            if (repeats()) return false;
            for (int i = this.stage; i < stages; i++) {
                Optional<String> name = this.entry.sequence().get(i).name();
                if (name.isPresent() && !ends(AnimationManager.get(this.entry.animation(), name.get()), i)) return false;
            }
            return true;
        }

        private boolean repeats() {
            return !this.entry.sequence().isEmpty() && this.entry.loop().orElse(null) == ModelAnimation.LoopMode.LOOP;
        }

        private boolean ends(@Nullable BedrockAnimation clip, int index) {
            ModelAnimation.Stage stage = stage(index);
            if (clip == null) return stage != null;
            if (clip.length() <= 0.0F) return stage != null && stage.pause() > 0;
            if (clip.length() >= BedrockAnimation.ENDLESS || this.entry.speed() <= 0.0F) return false;
            return stage != null && stage.times().isPresent() || clip.playsOnce(mode(index));
        }

        private float ticksOf(@Nullable BedrockAnimation clip) {
            ModelAnimation.Stage stage = stage(this.stage);
            if (stage != null && stage.name().isEmpty()) return 0.0F;
            if (!ends(clip, this.stage)) return Float.POSITIVE_INFINITY;
            if (clip == null) return 0.0F;
            int times = stage == null ? 1 : stage.times().orElse(1);
            return Math.max(0.0F, clip.length()) * times * TICKS_PER_SECOND / Math.max(this.entry.speed(), 1.0E-4F)
                + (stage == null ? 0 : stage.pause());
        }

        private float time(BedrockAnimation clip, float elapsed) {
            ModelAnimation.Stage stage = stage(this.stage);
            float length = clip.length();
            if (stage != null && stage.times().isPresent() && length > 0.0F) {
                return elapsed >= length * stage.times().get() ? length : elapsed % length;
            }
            float time = clip.timeFor(elapsed, mode(this.stage));
            return time < 0.0F ? length : time;
        }

        private float age(Entity entity, float partialTick) {
            return Math.max(0.0F, (entity.tickCount - this.startTick) + partialTick - this.startOffset);
        }

        @Nullable
        private ModelAnimation.Stage stage(int index) {
            if (this.entry == null) return null;
            List<ModelAnimation.Stage> sequence = this.entry.sequence();
            return index < sequence.size() ? sequence.get(index) : null;
        }

        @Nullable
        private BedrockAnimation clip() {
            int epoch = AnimationManager.epoch();
            if (this.clipEpoch != epoch) {
                this.clip = this.entry == null ? null : findClip(stage(this.stage));
                this.clipTicks = this.entry == null ? 0.0F : ticksOf(this.clip);
                this.clipEpoch = epoch;
            }
            return this.clip;
        }

        @Nullable
        private BedrockAnimation findClip(@Nullable ModelAnimation.Stage stage) {
            if (stage != null) {
                return stage.name().isEmpty() ? null : AnimationManager.get(this.entry.animation(), stage.name().get());
            }
            return this.vanillaModel
                ? AnimationManager.get(this.entry.animation(), this.entry.name().orElse(null))
                : AnimationPlayer.animation(this.entry);
        }

        @Nullable
        private ModelAnimation.LoopMode mode(int index) {
            ModelAnimation.LoopMode whole = this.entry.loop().orElse(null);
            ModelAnimation.Stage stage = stage(index);
            if (stage == null) return whole;
            if (stage.loop().isPresent()) return stage.loop().get();
            if (whole == null) return null;
            boolean last = index == this.entry.sequence().size() - 1;
            return last && whole != ModelAnimation.LoopMode.LOOP ? whole : ModelAnimation.LoopMode.ONCE;
        }

        private void playSounds(Entity entity, BedrockAnimation clip, float time) {
            BedrockAnimation.Sound[] sounds = clip.sounds();
            if (sounds.length == 0 || time == this.soundTime) return;
            float before = this.soundTime;
            boolean missed = before >= 0.0F && entity.tickCount - this.soundTick > SOUND_GAP;
            this.soundTime = time;
            this.soundTick = entity.tickCount;
            if (missed || entity.isSilent()) return;
            boolean wrapped = time < before;
            for (int i = 0; i < sounds.length; i++) {
                BedrockAnimation.Sound sound = sounds[i];
                boolean passed = wrapped
                    ? sound.time() > before || sound.time() <= time
                    : sound.time() > before && sound.time() <= time;
                if (!passed) continue;
                entity.level().playLocalSound(entity.getX(), entity.getY(), entity.getZ(), Sounds.event(sound.id()),
                    entity.getSoundSource(), sound.volume(), sound.pitch(), false);
            }
        }
    }

    private record Trigger(@Nullable String name, @Nullable String controller,
                           @Nullable List<ModelAnimation> only, boolean stop, int tick) {

        private Trigger aged(int ticks) {
            return new Trigger(this.name, this.controller, this.only, this.stop, this.tick - ticks);
        }

        private boolean reaches(ModelAnimation animations, ModelAnimation.Controller target) {
            if (this.controller != null && !this.controller.equals(target.name())) return false;
            if (this.name != null && !target.hears(this.name)) return false;
            if (this.only == null) return true;
            for (int i = 0; i < this.only.size(); i++) {
                if (this.only.get(i) == animations) return true;
            }
            return false;
        }
    }

    private static final class Tracks {
        private static final int REMEMBERED = 8;

        private final Trigger[] triggers = new Trigger[REMEMBERED];
        private int serial;
        private int renders;
        private long used;
        private WeakReference<Entity> owner = new WeakReference<>(null);
        private int tick;
        private Track[] tracks = new Track[2];
        private int size;

        private void add(@Nullable String name, @Nullable String controller, @Nullable List<ModelAnimation> only, boolean stop, int tick) {
            this.serial++;
            this.triggers[this.serial % REMEMBERED] = new Trigger(name, controller, only, stop, tick);
        }

        private Track track(ResourceLocation model, ModelAnimation animations, int controller) {
            Track stale = null;
            for (int i = 0; i < this.size; i++) {
                Track track = this.tracks[i];
                if (track.controller != controller || track.model != model && !track.model.equals(model)) continue;
                if (track.animations == animations) return track;
                if (stale == null && track.seen < this.renders - 1) stale = track;
            }
            if (stale != null) {
                stale.animations = animations;
                stale.dropped = true;
                return stale;
            }
            if (this.size == this.tracks.length) {
                Track[] grown = new Track[this.size * 2];
                System.arraycopy(this.tracks, 0, grown, 0, this.size);
                this.tracks = grown;
            }
            Track track = new Track(model, animations, controller);
            this.tracks[this.size++] = track;
            return track;
        }

        private void keepUp(Entity entity) {
            if (this.owner.get() != entity) this.owner = new WeakReference<>(entity);
            else if (entity.tickCount < this.tick) age(this.tick - entity.tickCount);
            this.tick = entity.tickCount;
        }

        private void age(int ticks) {
            for (int i = 0; i < REMEMBERED; i++) {
                if (this.triggers[i] != null) this.triggers[i] = this.triggers[i].aged(ticks);
            }
            for (int i = 0; i < this.size; i++) {
                this.tracks[i].startTick -= ticks;
                this.tracks[i].soundTick -= ticks;
            }
        }

        private void dropAll(ResourceLocation model) {
            for (int i = 0; i < this.size; i++) {
                Track track = this.tracks[i];
                if (track.model == model || track.model.equals(model)) track.dropped = true;
            }
        }
    }
}
