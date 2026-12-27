package dev.overgrown.apoli.data;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public record ModelAnimation(List<Entry> entries, List<Controller> controllers, boolean simple) {

    private static final Set<ResourceLocation> WARNED = new HashSet<>();

    public enum LoopMode {
        ONCE,
        HOLD,
        LOOP;

        public static final Codec<LoopMode> CODEC = Codec.either(Codec.BOOL, Codec.STRING).comapFlatMap(
            either -> either.map(
                flag -> DataResult.success(flag ? LOOP : ONCE),
                LoopMode::byName),
            mode -> mode == HOLD ? Either.right("hold_on_last_frame") : Either.left(mode == LOOP));

        private static DataResult<LoopMode> byName(String raw) {
            return switch (raw.toLowerCase(java.util.Locale.ROOT)) {
                case "true", "loop" -> DataResult.success(LOOP);
                case "false", "once", "play_once" -> DataResult.success(ONCE);
                case "hold", "hold_on_last_frame" -> DataResult.success(HOLD);
                default -> DataResult.error(() -> "'" + raw + "' is not a loop mode. Use true, false, or "
                    + "\"hold_on_last_frame\" to freeze on the final keyframe.");
            };
        }
    }

    public static final Codec<ModelAnimation> CODEC = Codec.either(Entry.CODEC, Entry.LIST_CODEC)
        .xmap(
            either -> either.map(e -> of(List.of(e)), ModelAnimation::of),
            animation -> animation.entries.size() == 1
                ? Either.left(animation.entries.get(0))
                : Either.right(animation.entries)
        );

    private static ModelAnimation of(List<Entry> entries) {
        Map<String, List<Entry>> grouped = new LinkedHashMap<>(4);
        boolean simple = true;
        for (Entry entry : entries) {
            grouped.computeIfAbsent(entry.controller, name -> new ArrayList<>(entries.size())).add(entry);
            simple &= entry.transition <= 0.0F && entry.trigger.isEmpty() && entry.sequence.isEmpty();
        }
        List<Controller> controllers = new ArrayList<>(grouped.size());
        grouped.forEach((name, members) -> controllers.add(
            new Controller(name, List.copyOf(members), members.stream().anyMatch(entry -> entry.trigger.isPresent()))));
        return new ModelAnimation(entries, List.copyOf(controllers), simple && controllers.size() == 1);
    }

    public boolean hears(String trigger) {
        for (int i = 0; i < this.controllers.size(); i++) {
            if (this.controllers.get(i).hears(trigger)) return true;
        }
        return false;
    }

    public boolean hasTriggers() {
        for (int i = 0; i < this.controllers.size(); i++) {
            if (this.controllers.get(i).hasTriggers()) return true;
        }
        return false;
    }

    public record Controller(String name, List<Entry> entries, boolean hasTriggers) {

        public int select(Entity entity) {
            EntityCtx ctx = null;
            for (int i = 0; i < this.entries.size(); i++) {
                Entry entry = this.entries.get(i);
                if (entry.trigger.isPresent()) continue;
                if (entry.condition.isPresent()) {
                    if (ctx == null) ctx = new EntityCtx(entity, entity.level());
                    if (!passes(entry, ctx)) continue;
                }
                return i;
            }
            return -1;
        }

        public boolean hears(String trigger) {
            for (int i = 0; i < this.entries.size(); i++) {
                Optional<String> own = this.entries.get(i).trigger;
                if (own.isPresent() && own.get().equals(trigger)) return true;
            }
            return false;
        }

        public int triggered(String trigger, Entity entity) {
            for (int i = 0; i < this.entries.size(); i++) {
                Entry entry = this.entries.get(i);
                if (entry.trigger.isEmpty() || !entry.trigger.get().equals(trigger)) continue;
                if (entry.condition.isPresent() && !passes(entry, new EntityCtx(entity, entity.level()))) continue;
                return i;
            }
            return -1;
        }
    }

    private static boolean passes(Entry entry, EntityCtx ctx) {
        try {
            return entry.condition.get().test(ctx);
        } catch (Throwable t) {
            if (WARNED.add(entry.animation)) {
                Apoli.LOGGER.warn("[Apoli] A condition on an 'animations' entry for '{}' threw while the model was being drawn, "
                    + "so that entry is being skipped. Conditions that need the server — predicate, command, scoreboard, "
                    + "advancement, stat — cannot be evaluated in a render layer.", entry.animation, t);
            }
            return false;
        }
    }

    public record Stage(Optional<String> name, Optional<LoopMode> loop, Optional<Integer> times, int pause) {
        private static final Codec<Stage> OBJECT_CODEC = RecordCodecBuilder.<Stage>create(i -> i.group(
            Codec.STRING.optionalFieldOf("name").forGetter(Stage::name),
            LoggedOptionalField.of("loop", LoopMode.CODEC).forGetter(Stage::loop),
            LoggedOptionalField.of("times", Codec.intRange(1, Integer.MAX_VALUE)).forGetter(Stage::times),
            LoggedOptionalField.of("wait", Codec.intRange(0, Integer.MAX_VALUE), 0).forGetter(Stage::pause)
        ).apply(i, Stage::new)).comapFlatMap(
            stage -> stage.name.isPresent() || stage.pause > 0
                ? DataResult.success(stage)
                : DataResult.error(() -> "a step of a 'sequence' needs either the 'name' of a clip or a 'wait' in ticks"),
            stage -> stage);

        public static final Codec<Stage> CODEC = Codec.either(Codec.STRING, OBJECT_CODEC).xmap(
            either -> either.map(name -> new Stage(Optional.of(name), Optional.empty(), Optional.empty(), 0), stage -> stage),
            stage -> stage.name.isPresent() && stage.loop.isEmpty() && stage.times.isEmpty() && stage.pause == 0
                ? Either.left(stage.name.get())
                : Either.right(stage));
    }

    public record Entry(
        ResourceLocation animation,
        Optional<String> name,
        Optional<EntityCondition> condition,
        float speed,
        Optional<LoopMode> loop,
        float transition,
        String controller,
        Optional<String> trigger,
        List<Stage> sequence,
        boolean additive
    ) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            IdCodecs.ID.fieldOf("animation").forGetter(Entry::animation),
            Codec.STRING.optionalFieldOf("name").forGetter(Entry::name),
            LoggedOptionalField.strict("condition", EntityCondition.CODEC).forGetter(Entry::condition),
            Codec.FLOAT.optionalFieldOf("speed", 1.0F).forGetter(Entry::speed),
            LoopMode.CODEC.optionalFieldOf("loop").forGetter(Entry::loop),
            LoggedOptionalField.of("transition", Codec.floatRange(0.0F, Float.MAX_VALUE), 0.0F).forGetter(Entry::transition),
            LoggedOptionalField.of("controller", Codec.STRING, "").forGetter(Entry::controller),
            LoggedOptionalField.of("trigger", Codec.STRING).forGetter(Entry::trigger),
            LoggedOptionalField.of("sequence", Stage.CODEC.listOf(), List.<Stage>of()).forGetter(Entry::sequence),
            LoggedOptionalField.of("additive", Codec.BOOL, false).forGetter(Entry::additive)
        ).apply(i, Entry::new));

        public static final Codec<List<Entry>> LIST_CODEC = new Codec<>() {
            @Override
            public <T> DataResult<Pair<List<Entry>, T>> decode(DynamicOps<T> ops, T input) {
                return ops.getStream(input).map(stream -> {
                    List<Entry> out = new ArrayList<>();
                    stream.forEach(element -> CODEC.parse(ops, element)
                        .resultOrPartial(error -> Apoli.LOGGER.warn(
                            "[Apoli] Skipping one entry of an 'animations' list — {}. Every other entry still loads.", error))
                        .ifPresent(out::add));
                    return Pair.of(List.copyOf(out), input);
                });
            }

            @Override
            public <T> DataResult<T> encode(List<Entry> input, DynamicOps<T> ops, T prefix) {
                return CODEC.listOf().encode(input, ops, prefix);
            }
        };
    }
}
