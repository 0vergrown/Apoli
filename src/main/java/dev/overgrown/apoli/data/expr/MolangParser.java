package dev.overgrown.apoli.data.expr;

import dev.overgrown.apoli.power.PowerContainer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

public final class MolangParser {

    @FunctionalInterface
    public interface Queries {
        @Nullable
        ExprNode find(String name, @Nullable String argument) throws ExprParseException;
    }

    private static final int MAX_DEPTH = 64;
    private static final double EPSILON = 1.0E-5;
    private static final ExprNode ZERO = new ExprNodes.Const(0.0);
    private static final ExprNode ONE = new ExprNodes.Const(1.0);

    private final String src;
    private final Queries queries;
    private final Map<String, ExprNode> locals = new HashMap<>(4);
    private int pos;
    private int depth;

    private MolangParser(String src, Queries queries) {
        this.src = src;
        this.queries = queries;
    }

    public static ExprNode parse(String src, Queries queries) throws ExprParseException {
        return new MolangParser(src, queries).program();
    }

    private ExprNode program() throws ExprParseException {
        ExprNode last = ZERO;
        while (true) {
            skip();
            if (this.pos >= this.src.length()) return last;
            if (take(';')) continue;
            int start = this.pos;
            String word = word();
            if (word != null && word.equals("return")) {
                skip();
                if (this.pos >= this.src.length() || this.src.charAt(this.pos) == ';') return ZERO;
                last = expression();
                endOfStatement();
                return last;
            }
            if (word != null && assigns()) {
                last = expression();
                this.locals.put(word, last);
            } else {
                this.pos = start;
                last = expression();
            }
            endOfStatement();
        }
    }

    private void endOfStatement() throws ExprParseException {
        skip();
        if (this.pos < this.src.length() && this.src.charAt(this.pos) != ';') {
            throw new ExprParseException("'" + this.src.charAt(this.pos) + "' was not expected here", this.pos);
        }
    }

    private boolean assigns() {
        skip();
        if (peek() != '=' || peek(1) == '=') return false;
        this.pos++;
        return true;
    }

    private ExprNode expression() throws ExprParseException {
        if (++this.depth > MAX_DEPTH) throw new ExprParseException("the expression is nested too deeply", this.pos);
        ExprNode result = or();
        skip();
        if (take('?')) {
            ExprNode then = expression();
            skip();
            ExprNode otherwise = take(':') ? expression() : ZERO;
            result = fold(new ExprNodes.If(result, then, otherwise));
        }
        this.depth--;
        return result;
    }

    private ExprNode or() throws ExprParseException {
        ExprNode left = and();
        while (operator("||")) {
            left = fold(new ExprNodes.OrN(new ExprNode[]{left, and()}));
        }
        return left;
    }

    private ExprNode and() throws ExprParseException {
        ExprNode left = equality();
        while (operator("&&")) {
            left = fold(new ExprNodes.AndN(new ExprNode[]{left, equality()}));
        }
        return left;
    }

    private ExprNode equality() throws ExprParseException {
        ExprNode left = comparison();
        while (true) {
            if (operator("==")) {
                left = pair((a, b) -> Math.abs(a - b) < EPSILON ? 1.0 : 0.0, left, comparison());
            } else if (operator("!=")) {
                left = pair((a, b) -> Math.abs(a - b) < EPSILON ? 0.0 : 1.0, left, comparison());
            } else {
                return left;
            }
        }
    }

    private ExprNode comparison() throws ExprParseException {
        ExprNode left = sum();
        while (true) {
            if (operator("<=")) {
                left = binary(ExprNodes.Op.LE, left, sum());
            } else if (operator(">=")) {
                left = binary(ExprNodes.Op.GE, left, sum());
            } else if (operator("<")) {
                left = binary(ExprNodes.Op.LT, left, sum());
            } else if (operator(">")) {
                left = binary(ExprNodes.Op.GT, left, sum());
            } else {
                return left;
            }
        }
    }

    private ExprNode sum() throws ExprParseException {
        ExprNode left = product();
        while (true) {
            if (operator("+")) {
                left = binary(ExprNodes.Op.ADD, left, product());
            } else if (operator("-")) {
                left = binary(ExprNodes.Op.SUB, left, product());
            } else {
                return left;
            }
        }
    }

    private ExprNode product() throws ExprParseException {
        ExprNode left = unary();
        while (true) {
            if (operator("*")) {
                left = binary(ExprNodes.Op.MUL, left, unary());
            } else if (operator("/")) {
                left = pair((a, b) -> b == 0.0 ? a : a / b, left, unary());
            } else if (operator("%")) {
                left = pair((a, b) -> b == 0.0 ? a : a % b, left, unary());
            } else {
                return left;
            }
        }
    }

    private ExprNode unary() throws ExprParseException {
        skip();
        if (++this.depth > MAX_DEPTH) throw new ExprParseException("the expression is nested too deeply", this.pos);
        ExprNode result;
        if (take('-')) {
            result = fold(new ExprNodes.Neg(unary()));
        } else if (take('+')) {
            result = unary();
        } else if (peek() == '!' && peek(1) != '=') {
            this.pos++;
            result = single(a -> a == 0.0 ? 1.0 : 0.0, unary());
        } else {
            result = primary();
            if (operator("^")) result = binary(ExprNodes.Op.POW, result, unary());
        }
        this.depth--;
        return result;
    }

    private ExprNode primary() throws ExprParseException {
        skip();
        int start = this.pos;
        char c = peek();
        if (c == '(') {
            this.pos++;
            ExprNode inner = expression();
            close(start);
            return inner;
        }
        if (digit(c) || c == '.' && digit(peek(1))) return number();
        String word = word();
        if (word == null) {
            throw new ExprParseException(this.pos >= this.src.length()
                ? "the expression ends too early" : "'" + c + "' was not expected here", this.pos);
        }
        return named(word, start);
    }

    private ExprNode named(String name, int start) throws ExprParseException {
        String argument = null;
        List<ExprNode> args = List.of();
        skip();
        if (take('(')) {
            int open = this.pos - 1;
            args = new ArrayList<>(3);
            skip();
            if (!take(')')) {
                do {
                    skip();
                    if (peek() == '\'') {
                        argument = text();
                    } else {
                        args.add(expression());
                    }
                    skip();
                } while (take(','));
                close(open);
            }
        }
        if (name.startsWith("math.")) return math(name.substring(5), args, start);
        ExprNode local = this.locals.get(name);
        if (local != null) return local;
        switch (name) {
            case "true":
                return ONE;
            case "false":
                return ZERO;
            case "pi":
                return new ExprNodes.Const(Math.PI);
            case "e":
                return new ExprNodes.Const(Math.E);
            default:
                break;
        }
        if (name.startsWith("variable.") || name.startsWith("temp.") || name.startsWith("context.")) return ZERO;
        ExprNode found = this.queries.find(name, argument);
        return found == null ? ZERO : fold(found);
    }

    private ExprNode math(String name, List<ExprNode> a, int start) throws ExprParseException {
        return switch (name) {
            case "pi" -> new ExprNodes.Const(Math.PI);
            case "abs" -> single(Math::abs, arg(a, 0, 1, name, start));
            case "acos" -> single(v -> Math.toDegrees(Math.acos(Mth.clamp(v, -1.0, 1.0))), arg(a, 0, 1, name, start));
            case "asin" -> single(v -> Math.toDegrees(Math.asin(Mth.clamp(v, -1.0, 1.0))), arg(a, 0, 1, name, start));
            case "atan" -> single(v -> Math.toDegrees(Math.atan(v)), arg(a, 0, 1, name, start));
            case "atan2" -> pair((y, x) -> Math.toDegrees(Math.atan2(y, x)), arg(a, 0, 2, name, start), arg(a, 1, 2, name, start));
            case "ceil" -> single(Math::ceil, arg(a, 0, 1, name, start));
            case "floor" -> single(Math::floor, arg(a, 0, 1, name, start));
            case "round" -> single(v -> (double) Math.round(v), arg(a, 0, 1, name, start));
            case "trunc" -> single(v -> v < 0.0 ? Math.ceil(v) : Math.floor(v), arg(a, 0, 1, name, start));
            case "sin" -> single(v -> Math.sin(Math.toRadians(v)), arg(a, 0, 1, name, start));
            case "cos" -> single(v -> Math.cos(Math.toRadians(v)), arg(a, 0, 1, name, start));
            case "exp" -> single(Math::exp, arg(a, 0, 1, name, start));
            case "ln" -> single(Math::log, arg(a, 0, 1, name, start));
            case "sqrt" -> single(v -> Math.sqrt(Math.max(0.0, v)), arg(a, 0, 1, name, start));
            case "to_deg" -> single(Math::toDegrees, arg(a, 0, 1, name, start));
            case "to_rad" -> single(Math::toRadians, arg(a, 0, 1, name, start));
            case "sign" -> single(Math::signum, arg(a, 0, 1, name, start));
            case "hermite_blend" -> single(v -> v * v * (3.0 - 2.0 * v), arg(a, 0, 1, name, start));
            case "min_angle" -> single(Mth::wrapDegrees, arg(a, 0, 1, name, start));
            case "min" -> pair(Math::min, arg(a, 0, 2, name, start), arg(a, 1, 2, name, start));
            case "max" -> pair(Math::max, arg(a, 0, 2, name, start), arg(a, 1, 2, name, start));
            case "mod" -> pair((v, by) -> by == 0.0 ? v : v % by, arg(a, 0, 2, name, start), arg(a, 1, 2, name, start));
            case "pow" -> pair(Math::pow, arg(a, 0, 2, name, start), arg(a, 1, 2, name, start));
            case "clamp" -> triple((v, low, high) -> Math.max(low, Math.min(high, v)), a, name, start);
            case "lerp" -> triple((from, to, by) -> from + (to - from) * by, a, name, start);
            case "lerprotate" -> triple((from, to, by) -> from + Mth.wrapDegrees(to - from) * by, a, name, start);
            case "random" -> a.size() < 2
                ? new ExprNodes.RUni(ZERO, a.isEmpty() ? ONE : a.get(0))
                : new ExprNodes.RUni(a.get(0), a.get(1));
            case "random_integer" -> a.size() < 2
                ? new ExprNodes.RUnid(ZERO, arg(a, 0, 1, name, start))
                : new ExprNodes.RUnid(a.get(0), a.get(1));
            case "die_roll" -> new Roll(arg(a, 0, 3, name, start), arg(a, 1, 3, name, start), arg(a, 2, 3, name, start), false);
            case "die_roll_integer" -> new Roll(arg(a, 0, 3, name, start), arg(a, 1, 3, name, start), arg(a, 2, 3, name, start), true);
            default -> throw new ExprParseException("'math." + name + "' is not a Molang function", start);
        };
    }

    private static ExprNode arg(List<ExprNode> args, int index, int needed, String name, int start) throws ExprParseException {
        if (index < args.size()) return args.get(index);
        throw new ExprParseException("'math." + name + "' needs " + needed + (needed == 1 ? " argument" : " arguments")
            + " but got " + args.size(), start);
    }

    private static ExprNode single(DoubleUnaryOperator fn, ExprNode a) {
        return fold(new ExprNodes.Fn1(fn, a));
    }

    private static ExprNode pair(DoubleBinaryOperator fn, ExprNode a, ExprNode b) {
        return fold(new ExprNodes.Fn2(fn, a, b));
    }

    private static ExprNode triple(ExprNodes.DoubleTernaryOperator fn, List<ExprNode> args, String name, int start)
        throws ExprParseException {
        return fold(new ExprNodes.Fn3(fn, arg(args, 0, 3, name, start), arg(args, 1, 3, name, start), arg(args, 2, 3, name, start)));
    }

    private static ExprNode binary(ExprNodes.Op op, ExprNode left, ExprNode right) {
        return fold(new ExprNodes.Bin(op, left, right));
    }

    private static ExprNode fold(ExprNode node) {
        return node.isConstant() && !(node instanceof ExprNodes.Const)
            ? new ExprNodes.Const(node.eval(null, null, null, 0.0))
            : node;
    }

    private ExprNode number() throws ExprParseException {
        int start = this.pos;
        while (digit(peek())) this.pos++;
        if (peek() == '.') {
            this.pos++;
            while (digit(peek())) this.pos++;
        }
        char c = peek();
        if (c == 'e' || c == 'E') {
            int sign = peek(1) == '-' || peek(1) == '+' ? 1 : 0;
            if (digit(peek(1 + sign))) {
                this.pos += 1 + sign;
                while (digit(peek())) this.pos++;
            }
        }
        String raw = this.src.substring(start, this.pos);
        if (peek() == 'f' || peek() == 'F') this.pos++;
        try {
            return new ExprNodes.Const(Double.parseDouble(raw));
        } catch (NumberFormatException e) {
            throw new ExprParseException("'" + raw + "' is not a number", start);
        }
    }

    private String text() throws ExprParseException {
        int start = this.pos++;
        int end = this.src.indexOf('\'', this.pos);
        if (end < 0) throw new ExprParseException("the text starting here has no closing quote", start);
        String text = this.src.substring(this.pos, end);
        this.pos = end + 1;
        return text;
    }

    @Nullable
    private String word() {
        char c = peek();
        if (!letter(c)) return null;
        int start = this.pos;
        while (letter(peek()) || digit(peek()) || peek() == '.' && letter(peek(1))) this.pos++;
        String word = this.src.substring(start, this.pos).toLowerCase(Locale.ROOT);
        if (word.length() < 3 || word.charAt(1) != '.') return word;
        return switch (word.charAt(0)) {
            case 'q' -> "query" + word.substring(1);
            case 'v' -> "variable" + word.substring(1);
            case 't' -> "temp" + word.substring(1);
            case 'c' -> "context" + word.substring(1);
            default -> word;
        };
    }

    private boolean operator(String symbol) {
        skip();
        if (!this.src.startsWith(symbol, this.pos)) return false;
        this.pos += symbol.length();
        return true;
    }

    private void close(int open) throws ExprParseException {
        skip();
        if (!take(')')) throw new ExprParseException("the '(' here is never closed", open);
    }

    private boolean take(char c) {
        if (peek() != c || this.pos >= this.src.length()) return false;
        this.pos++;
        return true;
    }

    private void skip() {
        while (this.pos < this.src.length() && Character.isWhitespace(this.src.charAt(this.pos))) this.pos++;
    }

    private char peek() {
        return peek(0);
    }

    private char peek(int ahead) {
        int at = this.pos + ahead;
        return at < this.src.length() ? this.src.charAt(at) : '\0';
    }

    private static boolean digit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean letter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
    }

    private record Roll(ExprNode rolls, ExprNode low, ExprNode high, boolean whole) implements ExprNode {
        private static final int MAX_ROLLS = 256;
        private static final double MAX_SPREAD = 1.0E9;

        @Override
        public double eval(@Nullable Entity entity, @Nullable PowerContainer container, @Nullable Level level, double value) {
            int count = (int) Math.min(MAX_ROLLS, this.rolls.eval(entity, container, level, value));
            double from = this.low.eval(entity, container, level, value);
            double to = this.high.eval(entity, container, level, value);
            double min = Math.min(from, to);
            double max = Math.max(from, to);
            if (!(max - min < MAX_SPREAD)) return 0.0;
            ThreadLocalRandom random = ThreadLocalRandom.current();
            double total = 0.0;
            for (int i = 0; i < count; i++) {
                total += this.whole
                    ? random.nextLong((long) Math.floor(min), (long) Math.ceil(max) + 1L)
                    : min + random.nextDouble() * (max - min);
            }
            return total;
        }
    }
}
