package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerResources;
import dev.overgrown.apoli.power.builtin.FunctionPower;
import dev.overgrown.apoli.power.builtin.FunctionWarnings;
import dev.overgrown.apoli.strings.StringExpression;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public final class RunFunctionAction implements ActionType<EntityCtx, RunFunctionAction.Cfg> {

    private static final Logger LOG = LogUtils.getLogger();

    public record Cfg(ResourceLocation function, Map<String, Dynamic<?>> arguments, boolean useExpressions,
                      Map<String, Expression> expressions, List<String> templates) {
        public Cfg {
            arguments = Map.copyOf(arguments);
            expressions = Map.copyOf(expressions);
            templates = List.copyOf(templates);
        }

        static DataResult<Cfg> of(ResourceLocation function, Map<String, Dynamic<?>> arguments, boolean useExpressions) {
            List<String> templates = new ArrayList<>();
            for (Map.Entry<String, Dynamic<?>> argument : arguments.entrySet()) {
                Optional<String> source = argument.getValue().asString().result();
                if (source.isPresent() && StringExpression.hasTemplate(source.get())) templates.add(argument.getKey());
            }
            if (!useExpressions) return DataResult.success(new Cfg(function, arguments, false, Map.of(), templates));
            Map<String, Dynamic<?>> fixed = new HashMap<>(arguments);
            Map<String, Expression> expressions = new HashMap<>();
            for (Map.Entry<String, Dynamic<?>> argument : arguments.entrySet()) {
                if (templates.contains(argument.getKey())) continue;
                Optional<String> source = argument.getValue().asString().result();
                if (source.isEmpty()) continue;
                Expression expression;
                try {
                    expression = Expression.of(source.get());
                } catch (IllegalArgumentException e) {
                    return DataResult.error(() -> "Argument \"" + argument.getKey() + "\" is not an expression: " + e.getMessage());
                }
                OptionalDouble constant = expression.constantValue();
                if (constant.isPresent()) fixed.put(argument.getKey(), number(argument.getValue(), constant.getAsDouble()));
                else expressions.put(argument.getKey(), expression);
            }
            return DataResult.success(new Cfg(function, fixed, true, expressions, templates));
        }
    }

    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
        IdCodecs.ID.fieldOf("function").forGetter(Cfg::function),
        Codec.unboundedMap(Codec.STRING, Codec.PASSTHROUGH).optionalFieldOf("arguments", Map.of()).forGetter(Cfg::arguments),
        Codec.BOOL.optionalFieldOf("use_expressions", false).forGetter(Cfg::useExpressions)
    ).apply(i, (function, arguments, useExpressions) -> new Cfg(function, arguments, useExpressions, Map.of(), List.of())))
        .flatXmap(cfg -> Cfg.of(cfg.function(), cfg.arguments(), cfg.useExpressions()), DataResult::success);

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Power power = ApoliPowers.get(cfg.function());
        if (power == null) {
            if (FunctionWarnings.first(cfg.function(), "unknown")) {
                LOG.warn("[Apoli] apoli:run_function referenced unknown power {}.", cfg.function());
            }
            return;
        }
        if (!(power.config() instanceof FunctionPower.Cfg function)) {
            if (FunctionWarnings.first(cfg.function(), "not_function")) {
                LOG.warn("[Apoli] apoli:run_function referenced {}, which is not an apoli:function.", cfg.function());
            }
            return;
        }
        if (power.condition().isPresent() && !power.condition().get().test(ctx)) return;
        FunctionPower.run(cfg.function(), function, fill(cfg, cfg.expressions().isEmpty() ? cfg.arguments() : evaluate(cfg, ctx), ctx), ctx);
    }

    private static Map<String, Dynamic<?>> evaluate(Cfg cfg, EntityCtx ctx) {
        Map<String, Dynamic<?>> arguments = new HashMap<>(cfg.arguments());
        for (Map.Entry<String, Expression> expression : cfg.expressions().entrySet()) {
            String name = expression.getKey();
            arguments.put(name, number(cfg.arguments().get(name), expression.getValue().eval(ctx.entity())));
        }
        return arguments;
    }

    private static Map<String, Dynamic<?>> fill(Cfg cfg, Map<String, Dynamic<?>> arguments, EntityCtx ctx) {
        if (cfg.templates().isEmpty()) return arguments;
        Map<String, Dynamic<?>> filled = new HashMap<>(arguments);
        for (int i = 0; i < cfg.templates().size(); i++) {
            String name = cfg.templates().get(i);
            Dynamic<?> argument = arguments.get(name);
            Object value = StringExpression.interpolateValue(argument.asString().result().orElse(""), ctx.raw(), ctx.level());
            filled.put(name, value instanceof Double number ? number(argument, number) : argument.createString((String) value));
        }
        return filled;
    }

    private static Dynamic<?> number(Dynamic<?> like, double value) {
        double shown = PowerResources.canonical(value);
        return PowerResources.isWhole(shown) && shown >= Integer.MIN_VALUE && shown <= Integer.MAX_VALUE
            ? like.createInt((int) shown) : like.createDouble(shown);
    }
}
