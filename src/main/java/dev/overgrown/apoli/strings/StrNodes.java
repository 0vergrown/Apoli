package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.NbtPathValue;
import dev.overgrown.apoli.data.expr.ExprVars;
import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class StrNodes {
    private StrNodes() {}

    public record Const(Object value) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            return value;
        }
    }

    public record Num(Expression expression) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            return entity != null ? expression.eval(entity) : expression.eval(level);
        }
    }

    public record Var(StrVars.StrVar var) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            return var.get(entity, level);
        }
    }

    public record Ref(ResourceLocation id, Expression number) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            if (entity == null) return 0.0;
            Object text = StringResourcePower.read(entity, id);
            return text != null ? text : number.eval(entity);
        }
    }

    public record Nbt(ExprVars.NbtRead read) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            Tag root = read.root().get(entity, read.needsContainer() && entity != null ? PowerContainer.of(entity) : null, level, 0);
            if (read.aggregator() != NbtPathValue.FIRST) return NbtPathValue.read(root, read.path(), read.aggregator());
            Tag tag = NbtPathValue.first(root, read.path());
            if (tag == null) return "";
            if (tag instanceof NumericTag number) return number.getAsDouble();
            return Strs.cap(tag.getAsString());
        }
    }

    public record Call(StrFunctions.Def def, StrNode[] args) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            return def.fn().apply(args, entity, level);
        }
    }

    public record Compare(StrNode left, Comparison op, boolean equality, StrNode right) implements StrNode {
        public static Compare of(StrNode left, String symbol, StrNode right) {
            return switch (symbol) {
                case "==", "=" -> new Compare(left, Comparison.EQUAL, true, right);
                case "!=", "<>" -> new Compare(left, Comparison.NOT_EQUAL, true, right);
                case "<" -> new Compare(left, Comparison.LESS, false, right);
                case "<=" -> new Compare(left, Comparison.LESS_EQUAL, false, right);
                case ">" -> new Compare(left, Comparison.GREATER, false, right);
                case ">=" -> new Compare(left, Comparison.GREATER_EQUAL, false, right);
                default -> new Compare(left, Comparison.EQUAL, false, right);
            };
        }

        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            Object l = left.eval(entity, level);
            Object r = right.eval(entity, level);
            if (r instanceof Double && left instanceof Nbt && "".equals(l)) l = 0.0;
            if (l instanceof Double && right instanceof Nbt && "".equals(r)) r = 0.0;
            if (equality && !(l instanceof Double && r instanceof Double)) {
                return Strs.bool(Strs.plain(l).equals(Strs.plain(r)) == (op == Comparison.EQUAL));
            }
            return Strs.bool(op.compare(Strs.number(l), Strs.number(r)));
        }
    }

    public record Logic(StrNode left, boolean and, StrNode right) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            boolean l = Strs.truthy(left.eval(entity, level));
            if (and ? !l : l) return Strs.bool(l);
            return Strs.bool(Strs.truthy(right.eval(entity, level)));
        }
    }

    public record Concat(StrNode[] parts) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            Object out = parts[0].eval(entity, level);
            for (int i = 1; i < parts.length; i++) out = Strs.concat(out, parts[i].eval(entity, level));
            return out;
        }
    }

    public record Template(Object[] parts) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            StringBuilder text = new StringBuilder();
            MutableComponent rich = null;
            for (Object part : parts) {
                Object value = part instanceof StrNode node ? node.eval(entity, level) : part;
                if (rich == null && value instanceof Component) {
                    rich = Component.empty();
                    if (!text.isEmpty()) rich.append(text.toString());
                }
                if (rich != null) {
                    rich.append(Strs.component(value));
                } else if (text.length() <= Strs.MAX_LENGTH) {
                    text.append(Strs.plain(value));
                }
            }
            return rich != null ? rich : Strs.cap(text.toString());
        }
    }
}
