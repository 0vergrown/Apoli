package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.expr.ExprParseException;
import dev.overgrown.apoli.data.expr.ExprParser;
import dev.overgrown.apoli.data.expr.ExprVars;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public final class StrParser {
    public static final class ParseException extends Exception {
        public ParseException(String message) {
            super(message);
        }
    }

    public record Result(StrNode root, boolean usesPeer) {}

    private enum K { STR, NUM, WORD, LP, RP, LB, RB, COMMA, PLUS, OP }

    private record Tok(K kind, int start, int end, String text) {}

    private final String src;
    private final List<Tok> toks;
    private boolean usesPeer;

    private StrParser(String src) throws ParseException {
        this.src = src;
        this.toks = tokenize(src);
    }

    public static Result template(String src) throws ParseException {
        List<Object> parts = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        boolean usesPeer = false;
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == '\\' && src.startsWith("${", i + 1)) {
                literal.append("${");
                i += 3;
                continue;
            }
            if (c == '$' && i + 1 < n && src.charAt(i + 1) == '{') {
                int close = closeBrace(src, i + 2);
                if (close < 0) throw new ParseException("\"${\" at " + i + " is never closed with \"}\"");
                if (!literal.isEmpty()) {
                    parts.add(literal.toString());
                    literal.setLength(0);
                }
                Result inner = expression(src.substring(i + 2, close));
                usesPeer |= inner.usesPeer();
                parts.add(inner.root());
                i = close + 1;
                continue;
            }
            literal.append(c);
            i++;
        }
        if (!literal.isEmpty()) parts.add(literal.toString());
        if (parts.isEmpty()) return new Result(new StrNodes.Const(""), false);
        if (parts.size() == 1 && parts.get(0) instanceof String s) return new Result(new StrNodes.Const(s), false);
        return new Result(new StrNodes.Template(parts.toArray()), usesPeer);
    }

    public static Result expression(String src) throws ParseException {
        ResourceLocation id = unusualId(src.trim());
        if (id == null) return parse(src);
        try {
            Result parsed = parse(src);
            return new Result(new StrNodes.WholeId(id, parsed.root()), parsed.usesPeer());
        } catch (ParseException e) {
            return new Result(new StrNodes.WholeId(id, null), false);
        }
    }

    private static ResourceLocation unusualId(String text) {
        int colon = text.indexOf(':');
        if (colon <= 0 || colon == text.length() - 1) return null;
        boolean plain = !Character.isDigit(text.charAt(0));
        for (int i = 0; i < colon && plain; i++) plain = text.charAt(i) != '-' && text.charAt(i) != '.';
        return plain ? null : ResourceLocation.tryParse(text);
    }

    private static Result parse(String src) throws ParseException {
        StrParser parser = new StrParser(src);
        if (parser.toks.isEmpty()) throw new ParseException("empty expression");
        StrNode root = parser.span(0, parser.toks.size());
        return new Result(root, parser.usesPeer);
    }

    public static int closeBrace(String text, int from) {
        int depth = 1;
        char quote = 0;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
                continue;
            }
            if (c == '\'' || c == '"') quote = c;
            else if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return i;
        }
        return -1;
    }

    private StrNode span(int a, int b) throws ParseException {
        if (a >= b) throw new ParseException("missing value in \"" + src + "\"");
        List<int[]> parts = new ArrayList<>(2);
        int depth = 0;
        int start = a;
        for (int i = a; i < b; i++) {
            K kind = toks.get(i).kind();
            if (kind == K.LP || kind == K.LB) depth++;
            else if (kind == K.RP || kind == K.RB) depth--;
            else if (kind == K.PLUS && depth == 0 && i > start && endsValue(toks.get(i - 1).kind())) {
                parts.add(new int[]{start, i});
                start = i + 1;
            }
        }
        parts.add(new int[]{start, b});
        if (hasLowOperator(a, b)) {
            if (hasNbtRead(a, b)) {
                StrNode split = logic(a, b);
                return split != null ? split : number(a, b);
            }
            try {
                StrNode number = number(a, b);
                ResourceLocation[] ids = ids(a, b);
                StrNode text = ids.length == 0 ? null : textSplit(a, b);
                return text == null ? number : new StrNodes.TextOrNumber(ids, text, number);
            } catch (ParseException e) {
                StrNode split = logic(a, b);
                if (split == null) throw e;
                return split;
            }
        }
        if (parts.size() == 1) return term(a, b);
        StrNode[] nodes = new StrNode[parts.size()];
        boolean allNumbers = true;
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = term(parts.get(i)[0], parts.get(i)[1]);
            if (!(nodes[i] instanceof StrNodes.Num)) allNumbers = false;
        }
        return allNumbers ? number(a, b) : new StrNodes.Concat(nodes);
    }

    private ResourceLocation[] ids(int a, int b) {
        List<ResourceLocation> ids = new ArrayList<>(2);
        for (int i = a; i < b; i++) {
            Tok tok = toks.get(i);
            ResourceLocation id = tok.kind() == K.WORD && tok.text().indexOf(':') > 0 ? ResourceLocation.tryParse(tok.text()) : null;
            if (id != null && !ids.contains(id)) ids.add(id);
        }
        return ids.toArray(new ResourceLocation[0]);
    }

    private StrNode textSplit(int a, int b) {
        try {
            return logic(a, b);
        } catch (ParseException e) {
            return null;
        }
    }

    private StrNode logic(int a, int b) throws ParseException {
        int or = findPair(a, b, '|');
        if (or >= 0) return new StrNodes.Logic(span(a, or), false, span(or + pairWidth(or, b), b));
        int and = findPair(a, b, '&');
        if (and >= 0) return new StrNodes.Logic(span(a, and), true, span(and + pairWidth(and, b), b));
        int depth = 0;
        int at = -1;
        int after = -1;
        String symbol = null;
        for (int i = a; i < b; i++) {
            Tok tok = toks.get(i);
            if (tok.kind() == K.LP || tok.kind() == K.LB) depth++;
            else if (tok.kind() == K.RP || tok.kind() == K.RB) depth--;
            else if (depth == 0 && isShift(i, b)) i++;
            else if (depth == 0 && tok.kind() == K.OP && isCompare(i, b)) {
                StringBuilder op = new StringBuilder(tok.text());
                int end = i + 1;
                while (end < b && toks.get(end).kind() == K.OP && toks.get(end).start() == toks.get(end - 1).end()
                    && "<>=".indexOf(toks.get(end).text().charAt(0)) >= 0) {
                    op.append(toks.get(end).text());
                    end++;
                }
                at = i;
                after = end;
                symbol = op.toString();
                i = end - 1;
            }
        }
        return at < 0 ? null : StrNodes.Compare.of(span(a, at), symbol, span(after, b));
    }

    private boolean isShift(int i, int b) {
        if (i + 1 >= b) return false;
        Tok tok = toks.get(i);
        Tok next = toks.get(i + 1);
        return (tok.text().equals("<") || tok.text().equals(">")) && tok.kind() == K.OP && next.kind() == K.OP
            && next.text().equals(tok.text()) && next.start() == tok.end();
    }

    private boolean isCompare(int i, int b) {
        char c = toks.get(i).text().charAt(0);
        if (c == '<' || c == '>' || c == '=') return true;
        return c == '!' && i + 1 < b && toks.get(i + 1).text().equals("=") && toks.get(i + 1).start() == toks.get(i).end();
    }

    private int findPair(int a, int b, char c) {
        int depth = 0;
        for (int i = a; i < b; i++) {
            Tok tok = toks.get(i);
            if (tok.kind() == K.LP || tok.kind() == K.LB) depth++;
            else if (tok.kind() == K.RP || tok.kind() == K.RB) depth--;
            else if (depth == 0 && tok.kind() == K.OP && tok.text().charAt(0) == c) return i;
        }
        return -1;
    }

    private int pairWidth(int i, int b) {
        Tok next = i + 1 < b ? toks.get(i + 1) : null;
        return next != null && next.kind() == K.OP && next.text().equals(toks.get(i).text()) && next.start() == toks.get(i).end() ? 2 : 1;
    }

    private boolean hasLowOperator(int a, int b) {
        int depth = 0;
        for (int i = a; i < b; i++) {
            Tok tok = toks.get(i);
            if (tok.kind() == K.LP || tok.kind() == K.LB) depth++;
            else if (tok.kind() == K.RP || tok.kind() == K.RB) depth--;
            else if (depth == 0 && tok.kind() == K.OP && ("&|?".indexOf(tok.text().charAt(0)) >= 0 || isCompare(i, b))) return true;
        }
        return false;
    }

    private boolean hasNbtRead(int a, int b) {
        for (int i = a; i + 1 < b; i++) {
            if (isNbtRead(i)) return true;
        }
        return false;
    }

    private boolean isNbtRead(int i) {
        Tok tok = toks.get(i);
        return tok.kind() == K.WORD && (tok.text().equals("nbt") || tok.text().equals("data"))
            && i + 1 < toks.size() && toks.get(i + 1).kind() == K.LB;
    }

    private static boolean endsValue(K kind) {
        return kind == K.STR || kind == K.NUM || kind == K.WORD || kind == K.RP || kind == K.RB;
    }

    private StrNode term(int a, int b) throws ParseException {
        if (a >= b) throw new ParseException("missing value in \"" + src + "\"");
        Tok first = toks.get(a);
        if (b - a == 1) {
            if (first.kind() == K.STR) return new StrNodes.Const(first.text());
            if (first.kind() == K.WORD) {
                StrVars.Resolved var = StrVars.resolve(first.text());
                if (var != null) {
                    usesPeer |= var.usesPeer();
                    return new StrNodes.Var(var.var());
                }
                if (first.text().indexOf(':') > 0) {
                    ResourceLocation id = ResourceLocation.tryParse(first.text());
                    if (id != null) return new StrNodes.Ref(id, parseNumber(first.text()));
                }
            }
        }
        if (first.kind() == K.LP && matching(a) == b - 1) {
            StrNode inner = span(a + 1, b - 1);
            return inner instanceof StrNodes.Num ? number(a, b) : inner;
        }
        if (isNbtRead(a) && b - a >= 3 && matching(a + 1) == b - 1) {
            String inner = src.substring(toks.get(a + 1).end(), toks.get(b - 1).start());
            try {
                ExprVars.NbtRead read = ExprVars.nbtRead(ExprParser.splitArguments(inner), first.text(), first.start());
                usesPeer |= read.needsPeer();
                return new StrNodes.Nbt(read);
            } catch (ExprParseException e) {
                throw new ParseException(e.getMessage());
            }
        }
        if (first.kind() == K.WORD && b - a >= 3 && toks.get(a + 1).kind() == K.LP && matching(a + 1) == b - 1) {
            StrFunctions.Def def = StrFunctions.get(first.text());
            if (def != null) {
                List<StrNode> args;
                try {
                    args = def.takesName() ? name(def, a + 2, b - 1) : arguments(a + 2, b - 1);
                } catch (ParseException e) {
                    if (!def.numericTwin()) throw e;
                    try {
                        return number(a, b);
                    } catch (ParseException ignored) {
                        throw e;
                    }
                }
                if (args.size() < def.minArgs() || args.size() > def.maxArgs()) {
                    throw new ParseException(def.name() + "(...) takes " + arity(def) + " argument(s), got " + args.size());
                }
                if (def.numericTwin() && args.stream().allMatch(arg -> arg instanceof StrNodes.Num)) return number(a, b);
                return new StrNodes.Call(def, args.toArray(new StrNode[0]));
            }
        }
        return number(a, b);
    }

    private List<StrNode> name(StrFunctions.Def def, int a, int b) throws ParseException {
        if (b - a != 1 || toks.get(a).kind() != K.WORD && toks.get(a).kind() != K.STR) {
            throw new ParseException(def.name() + "(...) takes one name");
        }
        return List.of(new StrNodes.Const(toks.get(a).text()));
    }

    private static String arity(StrFunctions.Def def) {
        if (def.maxArgs() == Integer.MAX_VALUE) return "at least " + def.minArgs();
        return def.minArgs() == def.maxArgs() ? Integer.toString(def.minArgs()) : def.minArgs() + " to " + def.maxArgs();
    }

    private List<StrNode> arguments(int a, int b) throws ParseException {
        List<StrNode> args = new ArrayList<>(3);
        if (a >= b) return args;
        int depth = 0;
        int start = a;
        for (int i = a; i < b; i++) {
            K kind = toks.get(i).kind();
            if (kind == K.LP || kind == K.LB) depth++;
            else if (kind == K.RP || kind == K.RB) depth--;
            else if (kind == K.COMMA && depth == 0) {
                args.add(span(start, i));
                start = i + 1;
            }
        }
        args.add(span(start, b));
        return args;
    }

    private int matching(int open) {
        int depth = 0;
        for (int i = open; i < toks.size(); i++) {
            K kind = toks.get(i).kind();
            if (kind == K.LP || kind == K.LB) depth++;
            else if ((kind == K.RP || kind == K.RB) && --depth == 0) return i;
        }
        return -1;
    }

    private StrNode number(int a, int b) throws ParseException {
        return new StrNodes.Num(parseNumber(src.substring(toks.get(a).start(), toks.get(b - 1).end())));
    }

    private Expression parseNumber(String source) throws ParseException {
        try {
            Expression parsed = Expression.of(source);
            usesPeer |= parsed.needsPeer();
            return parsed;
        } catch (IllegalArgumentException e) {
            throw new ParseException(e.getMessage());
        }
    }

    private static List<Tok> tokenize(String src) throws ParseException {
        List<Tok> out = new ArrayList<>();
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            int start = i;
            if (c == '\'' || c == '"') {
                StringBuilder text = new StringBuilder();
                i++;
                boolean closed = false;
                while (i < n) {
                    char d = src.charAt(i);
                    if (d == '\\' && i + 1 < n) {
                        char next = src.charAt(i + 1);
                        text.append(switch (next) {
                            case 'n' -> '\n';
                            case 't' -> '\t';
                            default -> next;
                        });
                        i += 2;
                        continue;
                    }
                    if (d == c) {
                        closed = true;
                        i++;
                        break;
                    }
                    text.append(d);
                    i++;
                }
                if (!closed) throw new ParseException("quote at " + start + " is never closed in \"" + src + "\"");
                out.add(new Tok(K.STR, start, i, text.toString()));
                continue;
            }
            K single = switch (c) {
                case '(' -> K.LP;
                case ')' -> K.RP;
                case '[' -> K.LB;
                case ']' -> K.RB;
                case ',' -> K.COMMA;
                case '+' -> K.PLUS;
                default -> null;
            };
            if (single != null) {
                out.add(new Tok(single, i, i + 1, String.valueOf(c)));
                i++;
                continue;
            }
            if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(src.charAt(i + 1)))) {
                while (i < n && (Character.isDigit(src.charAt(i)) || src.charAt(i) == '.')) i++;
                if (i < n && (src.charAt(i) == 'e' || src.charAt(i) == 'E')) {
                    int j = i + 1;
                    if (j < n && (src.charAt(j) == '+' || src.charAt(j) == '-')) j++;
                    if (j < n && Character.isDigit(src.charAt(j))) {
                        i = j;
                        while (i < n && Character.isDigit(src.charAt(i))) i++;
                    }
                }
                out.add(new Tok(K.NUM, start, i, src.substring(start, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                while (i < n && (Character.isLetterOrDigit(src.charAt(i)) || src.charAt(i) == '_')) i++;
                if (i + 1 < n && src.charAt(i) == ':' && isPathChar(src.charAt(i + 1))) {
                    i++;
                    while (i < n && isPathChar(src.charAt(i))) i++;
                }
                out.add(new Tok(K.WORD, start, i, src.substring(start, i)));
                continue;
            }
            out.add(new Tok(K.OP, i, i + 1, String.valueOf(c)));
            i++;
        }
        return out;
    }

    private static boolean isPathChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '/' || c == '-';
    }
}
