package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.data.Expression;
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

    public record Call(StrFunctions.Def def, StrNode[] args) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            return def.fn().apply(args, entity, level);
        }
    }

    public record Compare(StrNode left, String op, StrNode right) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            Object l = left.eval(entity, level);
            Object r = right.eval(entity, level);
            boolean equality = op.equals("==") || op.equals("=") || op.equals("!=") || op.equals("<>");
            if (equality && !(l instanceof Double && r instanceof Double)) {
                return Strs.plain(l).equals(Strs.plain(r)) == (op.equals("==") || op.equals("=")) ? 1.0 : 0.0;
            }
            double x = Strs.number(l);
            double y = Strs.number(r);
            boolean result = switch (op) {
                case "<" -> x < y;
                case "<=" -> x <= y;
                case ">" -> x > y;
                case ">=" -> x >= y;
                case "!=", "<>" -> x != y;
                default -> x == y;
            };
            return result ? 1.0 : 0.0;
        }
    }

    public record Logic(StrNode left, boolean and, StrNode right) implements StrNode {
        @Override
        public Object eval(@Nullable Entity entity, @Nullable Level level) {
            boolean l = Strs.truthy(left.eval(entity, level));
            if (and ? !l : l) return l ? 1.0 : 0.0;
            return Strs.truthy(right.eval(entity, level)) ? 1.0 : 0.0;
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
            Object[] values = new Object[parts.length];
            boolean rich = false;
            for (int i = 0; i < parts.length; i++) {
                Object part = parts[i];
                Object value = part instanceof StrNode node ? node.eval(entity, level) : part;
                if (value instanceof Component) rich = true;
                values[i] = value;
            }
            if (rich) {
                MutableComponent out = Component.empty();
                for (Object value : values) out.append(Strs.component(value));
                return out;
            }
            StringBuilder out = new StringBuilder();
            for (Object value : values) {
                out.append(Strs.plain(value));
                if (out.length() > Strs.MAX_LENGTH) return Strs.cap(out.toString());
            }
            return out.toString();
        }
    }
}
