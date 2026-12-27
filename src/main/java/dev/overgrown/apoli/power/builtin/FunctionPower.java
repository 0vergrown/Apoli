package dev.overgrown.apoli.power.builtin;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Placeholders;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public final class FunctionPower extends PowerType<FunctionPower.Cfg> {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_CACHE_ENTRIES = 8;
    private static final int MAX_DEPTH = 16;

    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    public static final class Body<A> {
        private final Codec<A> codec;
        private final Dynamic<?> source;
        private final List<String> parameters;
        private final @Nullable A constant;
        private final Map<List<Dynamic<?>>, A> cache = new LinkedHashMap<>(MAX_CACHE_ENTRIES, 0.75f, true);

        private Body(Codec<A> codec, Dynamic<?> source, List<String> parameters, @Nullable A constant) {
            this.codec = codec;
            this.source = source;
            this.parameters = parameters;
            this.constant = constant;
        }

        public Dynamic<?> source() {
            return source;
        }

        public List<String> parameters() {
            return parameters;
        }
    }

    public record Cfg(List<String> parameters, Optional<Body<EntityAction>> entityAction,
                      Optional<Body<BlockAction>> blockAction) {}

    private record Raw(Optional<Dynamic<?>> entityAction, Optional<Dynamic<?>> blockAction,
                       Optional<List<String>> parameters) {}

    public static final MapCodec<Cfg> CODEC = RecordCodecBuilder.<Raw>mapCodec(i -> i.group(
        Codec.PASSTHROUGH.optionalFieldOf("entity_action").forGetter(Raw::entityAction),
        Codec.PASSTHROUGH.optionalFieldOf("block_action").forGetter(Raw::blockAction),
        Codec.STRING.listOf().optionalFieldOf("parameters").forGetter(Raw::parameters)
    ).apply(i, Raw::new)).flatXmap(FunctionPower::build, cfg -> DataResult.success(new Raw(
        cfg.entityAction().map(Body::source), cfg.blockAction().map(Body::source), Optional.of(cfg.parameters()))));

    @Override
    public MapCodec<Cfg> configCodec() {
        return CODEC;
    }

    private static DataResult<Cfg> build(Raw raw) {
        List<Dynamic<?>> sources = Stream.concat(raw.entityAction().stream(), raw.blockAction().stream()).toList();
        if (sources.isEmpty()) {
            return DataResult.error(() -> "apoli:function needs an entity_action or a block_action");
        }
        return Placeholders.parameters("apoli:function", sources, raw.parameters()).flatMap(parameters ->
            body(EntityAction.CODEC, raw.entityAction(), parameters).flatMap(entityAction ->
                body(BlockAction.CODEC, raw.blockAction(), parameters).map(blockAction ->
                    new Cfg(parameters, entityAction, blockAction))));
    }

    private static <A> DataResult<Optional<Body<A>>> body(Codec<A> codec, Optional<Dynamic<?>> source,
                                                          List<String> parameters) {
        if (source.isEmpty()) return DataResult.success(Optional.empty());
        List<String> used = Placeholders.used(source.get(), parameters);
        if (!used.isEmpty()) return DataResult.success(Optional.of(new Body<>(codec, source.get(), used, null)));
        return codec.parse(source.get()).map(action -> Optional.of(new Body<>(codec, source.get(), used, action)));
    }

    public static void run(ResourceLocation powerId, Cfg cfg, Map<String, Dynamic<?>> arguments, EntityCtx ctx) {
        int[] depth = DEPTH.get();
        EntityAction action = prepare(powerId, "entity_action", cfg.entityAction(), arguments, depth[0]);
        if (action == null) return;
        depth[0]++;
        try {
            action.run(ctx);
        } finally {
            depth[0]--;
        }
    }

    public static void run(ResourceLocation powerId, Cfg cfg, Map<String, Dynamic<?>> arguments, BlockCtx ctx) {
        int[] depth = DEPTH.get();
        BlockAction action = prepare(powerId, "block_action", cfg.blockAction(), arguments, depth[0]);
        if (action == null) return;
        depth[0]++;
        try {
            action.run(ctx);
        } finally {
            depth[0]--;
        }
    }

    private static <A> @Nullable A prepare(ResourceLocation powerId, String field, Optional<Body<A>> body,
                                           Map<String, Dynamic<?>> arguments, int depth) {
        if (body.isEmpty()) {
            if (FunctionWarnings.first(powerId, field)) {
                LOG.warn("[Apoli] The apoli:function {} has no {} field, which the apoli:run_function that calls it needs.",
                    powerId, field);
            }
            return null;
        }
        if (depth >= MAX_DEPTH) {
            if (FunctionWarnings.first(powerId, "depth")) {
                LOG.warn("[Apoli] apoli:run_function stopped at depth {} on {}. Check for a function that calls itself.",
                    MAX_DEPTH, powerId);
            }
            return null;
        }
        return instantiate(powerId, body.get(), arguments);
    }

    private static <A> @Nullable A instantiate(ResourceLocation powerId, Body<A> body,
                                               Map<String, Dynamic<?>> arguments) {
        if (body.constant != null) return body.constant;

        List<Dynamic<?>> key = new ArrayList<>(body.parameters.size());
        for (String parameter : body.parameters) {
            Dynamic<?> value = arguments.get(parameter);
            if (value == null) {
                if (FunctionWarnings.first(powerId, "missing:" + parameter)) {
                    LOG.warn("[Apoli] apoli:run_function on {} is missing argument [{}].", powerId, parameter);
                }
                return null;
            }
            key.add(value);
        }

        synchronized (body.cache) {
            A cached = body.cache.get(key);
            if (cached != null) return cached;
        }

        A parsed = parse(body.codec, body.source, body.parameters, arguments)
            .resultOrPartial(err -> LOG.error("[Apoli] apoli:function {} failed to build with {}: {}",
                powerId, arguments, err))
            .orElse(null);
        if (parsed == null) return null;

        synchronized (body.cache) {
            body.cache.put(key, parsed);
            if (body.cache.size() > MAX_CACHE_ENTRIES) {
                var oldest = body.cache.keySet().iterator();
                oldest.next();
                oldest.remove();
            }
        }
        return parsed;
    }

    private static <A, T> DataResult<A> parse(Codec<A> codec, Dynamic<T> source, List<String> parameters,
                                              Map<String, Dynamic<?>> arguments) {
        DynamicOps<T> ops = source.getOps();
        return codec.parse(ops, Placeholders.substitute(ops, source.getValue(), parameters, arguments));
    }
}
