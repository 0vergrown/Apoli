package dev.overgrown.apoli.strings;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.power.ApoliPowers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class StringExpression {
    private static final String OPEN = "${";
    private static final int CACHE_LIMIT = 1024;
    private static final Map<String, StringExpression> TEMPLATES = new ConcurrentHashMap<>();
    private static final Map<String, StringExpression> EXPRESSIONS = new ConcurrentHashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static int cacheGeneration = Integer.MIN_VALUE;

    private record Wrapped(String expression) {}

    private static final Codec<Wrapped> OBJECT = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("expression").forGetter(Wrapped::expression)
    ).apply(i, Wrapped::new));

    public static final Codec<StringExpression> CODEC = Codec.either(Codec.STRING, OBJECT).comapFlatMap(
        either -> either.map(StringExpression::tryTemplate, wrapped -> tryExpression(wrapped.expression())),
        expr -> expr.wrapped ? Either.right(new Wrapped(expr.source)) : Either.left(expr.source));

    public static final StringExpression EMPTY = new StringExpression("", new StrNodes.Const(""), false, false);

    private final String source;
    private final StrNode root;
    private final boolean wrapped;
    private final boolean usesPeer;

    private StringExpression(String source, StrNode root, boolean wrapped, boolean usesPeer) {
        this.source = source;
        this.root = root;
        this.wrapped = wrapped;
        this.usesPeer = usesPeer;
    }

    public static StringExpression template(String source) throws StrParser.ParseException {
        StrParser.Result parsed = StrParser.template(source);
        return new StringExpression(source, parsed.root(), false, parsed.usesPeer());
    }

    public static StringExpression expression(String source) throws StrParser.ParseException {
        StrParser.Result parsed = StrParser.expression(source);
        return new StringExpression(source, parsed.root(), true, parsed.usesPeer());
    }

    private static DataResult<StringExpression> tryTemplate(String source) {
        try {
            return DataResult.success(template(source));
        } catch (StrParser.ParseException e) {
            return DataResult.error(() -> "Invalid string \"" + source + "\": " + e.getMessage());
        }
    }

    private static DataResult<StringExpression> tryExpression(String source) {
        try {
            return DataResult.success(expression(source));
        } catch (StrParser.ParseException e) {
            return DataResult.error(() -> "Invalid string expression \"" + source + "\": " + e.getMessage());
        }
    }

    public String source() {
        return source;
    }

    public boolean usesPeer() {
        return usesPeer;
    }

    public boolean isConstant() {
        return root instanceof StrNodes.Const;
    }

    public Object eval(@Nullable Entity entity, @Nullable Level level) {
        Object value = root.eval(entity, level == null && entity != null ? entity.level() : level);
        if (value instanceof Double) return Strs.plain(value);
        return value instanceof String text ? Strs.cap(text) : value;
    }

    public Object eval(@Nullable Entity entity) {
        return eval(entity, null);
    }

    public Component evalComponent(@Nullable Entity entity) {
        return Strs.component(eval(entity, null));
    }

    public static boolean hasTemplate(String text) {
        return text.contains(OPEN);
    }

    public static String interpolate(String text, @Nullable Entity entity, @Nullable Level level) {
        if (!hasTemplate(text)) return text;
        StringExpression parsed = cached(TEMPLATES, text, false);
        return parsed == null ? text : Strs.plain(parsed.eval(entity, level));
    }

    public static Object interpolateValue(String text, @Nullable Entity entity, @Nullable Level level) {
        if (!hasTemplate(text)) return text;
        StringExpression parsed = cached(TEMPLATES, text, false);
        if (parsed == null) return text;
        if (parsed.root instanceof StrNodes.Template template && template.parts().length == 1
            && template.parts()[0] instanceof StrNode node) {
            Object value = node.eval(entity, level == null && entity != null ? entity.level() : level);
            return value instanceof Double ? value : Strs.cap(Strs.plain(value));
        }
        return Strs.plain(parsed.eval(entity, level));
    }

    public static Component interpolate(Component text, @Nullable Entity entity, @Nullable Level level) {
        if (!StrInterp.hasTemplate(text)) return text;
        Level at = level == null && entity != null ? entity.level() : level;
        return StrInterp.rewrite(text, source -> {
            StringExpression parsed = cached(EXPRESSIONS, source, true);
            return parsed == null ? null : Strs.component(parsed.eval(entity, at));
        });
    }

    public static void clearCaches() {
        TEMPLATES.clear();
        EXPRESSIONS.clear();
        WARNED.clear();
    }

    public static @Nullable StringExpression cachedExpression(String source) {
        return cached(EXPRESSIONS, source, true);
    }

    private static @Nullable StringExpression cached(Map<String, StringExpression> cache, String source, boolean expression) {
        int generation = ApoliPowers.generation();
        if (generation != cacheGeneration) {
            cacheGeneration = generation;
            clearCaches();
        }
        StringExpression hit = cache.get(source);
        if (hit != null) return hit == EMPTY ? null : hit;
        StringExpression built;
        try {
            built = expression ? expression(source) : template(source);
        } catch (StrParser.ParseException e) {
            if (WARNED.add(source)) Apoli.LOGGER.warn("[Apoli] \"{}\" is shown as it is: {}", source, e.getMessage());
            built = EMPTY;
        }
        if (cache.size() >= CACHE_LIMIT) cache.clear();
        cache.putIfAbsent(source, built);
        return built == EMPTY ? null : built;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof StringExpression other && other.wrapped == wrapped && other.source.equals(source);
    }

    @Override
    public int hashCode() {
        return source.hashCode();
    }

    @Override
    public String toString() {
        return "StringExpression[" + source + "]";
    }
}
