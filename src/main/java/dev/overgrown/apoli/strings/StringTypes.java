package dev.overgrown.apoli.strings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.expr.ExprParseException;
import dev.overgrown.apoli.data.expr.ExprParser;
import dev.overgrown.apoli.data.expr.ExprVars;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.Locale;

public final class StringTypes {
    private StringTypes() {}

    public static void register() {
        PowerTypeRegistry.register(StringResourcePower.ID, new StringResourcePower());
        ActionTypes.ENTITY.register(Apoli.id("set_string_resource"), new SetStringResource());
        ConditionTypes.ENTITY.register(Apoli.id("string"), new StringCondition());
        registerNumberFunctions();
    }

    public record SetCfg(ResourceLocation resource, StringExpression value) {}

    public static final class SetStringResource implements ActionType<EntityCtx, SetCfg> {
        private static final MapCodec<SetCfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("resource").forGetter(SetCfg::resource),
            StringExpression.CODEC.fieldOf("value").forGetter(SetCfg::value)
        ).apply(i, SetCfg::new));

        @Override
        public MapCodec<SetCfg> codec() {
            return CODEC;
        }

        @Override
        public void run(SetCfg cfg, EntityCtx ctx) {
            Entity entity = ctx.raw();
            if (entity == null || entity.level().isClientSide) return;
            StringResourcePower.set(entity, cfg.resource(), cfg.value().eval(entity, ctx.level()));
        }
    }

    public enum Comparison implements StringRepresentable {
        EQUALS, NOT_EQUALS, CONTAINS, STARTS_WITH, ENDS_WITH, MATCHES, EMPTY, NOT_EMPTY;

        public static final Codec<Comparison> CODEC = StringRepresentable.fromEnum(Comparison::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean test(String value, String other, boolean ignoreCase) {
            if (ignoreCase && this != MATCHES) {
                value = value.toLowerCase(Locale.ROOT);
                other = other.toLowerCase(Locale.ROOT);
            }
            return switch (this) {
                case EQUALS -> value.equals(other);
                case NOT_EQUALS -> !value.equals(other);
                case CONTAINS -> value.contains(other);
                case STARTS_WITH -> value.startsWith(other);
                case ENDS_WITH -> value.endsWith(other);
                case MATCHES -> Strs.pattern(ignoreCase ? "(?i)" + other : other).matcher(value).matches();
                case EMPTY -> value.isEmpty();
                case NOT_EMPTY -> !value.isEmpty();
            };
        }
    }

    public record CondCfg(StringExpression value, Comparison comparison, StringExpression compareTo, boolean ignoreCase) {}

    public static final class StringCondition implements ConditionType<EntityCtx, CondCfg> {
        private static final MapCodec<CondCfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            StringExpression.CODEC.fieldOf("value").forGetter(CondCfg::value),
            Comparison.CODEC.optionalFieldOf("comparison", Comparison.EQUALS).forGetter(CondCfg::comparison),
            StringExpression.CODEC.optionalFieldOf("compare_to", StringExpression.EMPTY).forGetter(CondCfg::compareTo),
            Codec.BOOL.optionalFieldOf("ignore_case", false).forGetter(CondCfg::ignoreCase)
        ).apply(i, CondCfg::new));

        @Override
        public MapCodec<CondCfg> codec() {
            return CODEC;
        }

        @Override
        public boolean test(CondCfg cfg, EntityCtx ctx) {
            Entity entity = ctx.raw();
            Level level = ctx.level();
            String value = Strs.plain(cfg.value().eval(entity, level));
            String other = cfg.comparison() == Comparison.EMPTY || cfg.comparison() == Comparison.NOT_EMPTY
                ? "" : Strs.plain(cfg.compareTo().eval(entity, level));
            return cfg.comparison().test(value, other, cfg.ignoreCase());
        }
    }

    private static void registerNumberFunctions() {
        numberFunction("str_length", 1, 1, "length");
        numberFunction("str_number", 1, 1, "number");
        numberFunction("char_code", 1, 2, "code");
        numberFunction("str_index", 2, 2, "index_of");
        numberFunction("str_count", 2, 2, "count");
        numberFunction("str_matches", 2, 2, "matches");
        numberFunction("str_contains", 2, 2, "contains");
        numberFunction("str_equals", 2, 2, "equals");
    }

    private static void numberFunction(String name, int min, int max, String backing) {
        StrFunctions.Def def = StrFunctions.get(backing);
        if (def == null) return;
        ExprParser.registerBracketFunction(name, (args, fn, at) -> {
            if (args.size() < min || args.size() > max) {
                throw new ExprParseException(fn + "[...] takes " + (min == max ? min : min + " to " + max)
                    + " argument(s), got " + args.size(), at);
            }
            StrNode[] nodes = new StrNode[args.size()];
            boolean usesPeer = false;
            for (int i = 0; i < nodes.length; i++) {
                try {
                    StrParser.Result parsed = StrParser.expression(args.get(i));
                    nodes[i] = parsed.root();
                    usesPeer |= parsed.usesPeer();
                } catch (StrParser.ParseException e) {
                    throw new ExprParseException(fn + " argument \"" + args.get(i) + "\": " + e.getMessage(), at);
                }
            }
            return new ExprVars.ResolvedVar((e, c, l, v) -> Strs.number(def.fn().apply(nodes, e, l)), false, usesPeer);
        });
    }
}
