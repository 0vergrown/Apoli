package dev.overgrown.apoli.action.builtin;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerResources;
import dev.overgrown.apoli.power.builtin.FunctionPower;
import dev.overgrown.apoli.power.builtin.FunctionWarnings;
import dev.overgrown.apoli.strings.StringExpression;
import dev.overgrown.apoli.strings.StringResourcePower;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public record FunctionCall(ResourceLocation function, Map<String, Dynamic<?>> arguments, boolean useExpressions,
                           Map<String, Expression> expressions, List<String> templates) {

    private static final Logger LOG = LogUtils.getLogger();

    public static final MapCodec<FunctionCall> CODEC = RecordCodecBuilder.<FunctionCall>mapCodec(i -> i.group(
        IdCodecs.ID.fieldOf("function").forGetter(FunctionCall::function),
        Codec.unboundedMap(Codec.STRING, Codec.PASSTHROUGH).optionalFieldOf("arguments", Map.of())
            .forGetter(FunctionCall::arguments),
        Codec.BOOL.optionalFieldOf("use_expressions", false).forGetter(FunctionCall::useExpressions)
    ).apply(i, (function, arguments, useExpressions) ->
        new FunctionCall(function, arguments, useExpressions, Map.of(), List.of())))
        .flatXmap(call -> of(call.function(), call.arguments(), call.useExpressions()), DataResult::success);

    public FunctionCall {
        arguments = Map.copyOf(arguments);
        expressions = Map.copyOf(expressions);
        templates = List.copyOf(templates);
    }

    private static DataResult<FunctionCall> of(ResourceLocation function, Map<String, Dynamic<?>> arguments,
                                               boolean useExpressions) {
        List<String> templates = new ArrayList<>();
        for (Map.Entry<String, Dynamic<?>> argument : arguments.entrySet()) {
            Optional<String> source = argument.getValue().asString().result();
            if (source.isPresent() && StringExpression.hasTemplate(source.get())) templates.add(argument.getKey());
        }
        if (!useExpressions) {
            return DataResult.success(new FunctionCall(function, arguments, false, Map.of(), templates));
        }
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
        return DataResult.success(new FunctionCall(function, fixed, true, expressions, templates));
    }

    public @Nullable Power power() {
        Power power = ApoliPowers.get(function);
        if (power == null) {
            if (FunctionWarnings.first(function, "unknown")) {
                LOG.warn("[Apoli] apoli:run_function referenced unknown power {}.", function);
            }
            return null;
        }
        if (!(power.config() instanceof FunctionPower.Cfg)) {
            if (FunctionWarnings.first(function, "not_function")) {
                LOG.warn("[Apoli] apoli:run_function referenced {}, which is not an apoli:function.", function);
            }
            return null;
        }
        return power;
    }

    public Map<String, Dynamic<?>> evaluate(@Nullable Entity entity, Level level) {
        if (expressions.isEmpty() && templates.isEmpty()) return arguments;
        Map<String, Dynamic<?>> filled = new HashMap<>(arguments);
        for (Map.Entry<String, Expression> expression : expressions.entrySet()) {
            String name = expression.getKey();
            String text = StringResourcePower.textOf(entity, arguments.get(name).asString().result().orElse(""));
            if (text != null) {
                filled.put(name, arguments.get(name).createString(text));
                continue;
            }
            double value = entity == null ? expression.getValue().eval(level) : expression.getValue().eval(entity);
            filled.put(name, number(arguments.get(name), value));
        }
        for (int i = 0; i < templates.size(); i++) {
            String name = templates.get(i);
            Dynamic<?> argument = arguments.get(name);
            Object value = StringExpression.interpolateValue(argument.asString().result().orElse(""), entity, level);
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
