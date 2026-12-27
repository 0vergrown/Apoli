package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.power.PowerResources;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class Strs {
    public static final int MAX_LENGTH = 21845;
    public static final Double TRUE = 1.0;
    public static final Double FALSE = 0.0;

    public static Double bool(boolean value) {
        return value ? TRUE : FALSE;
    }
    private static final int PATTERN_CACHE_LIMIT = 256;
    private static final Map<String, Pattern> PATTERNS = new ConcurrentHashMap<>();
    private static final Pattern INVALID = Pattern.compile("(?!)");

    private Strs() {}

    public static String plain(Object value) {
        if (value instanceof String s) return s;
        if (value instanceof Component c) return c.getString();
        if (value instanceof Double d) return PowerResources.format(d);
        return value == null ? "" : value.toString();
    }

    public static Component component(Object value) {
        if (value instanceof Component c) return c;
        return Component.literal(plain(value));
    }

    public static double number(Object value) {
        if (value instanceof Double d) return d;
        String text = plain(value).trim();
        Double parsed = text.isEmpty() ? null : numeric(text);
        return parsed == null ? 0 : parsed;
    }

    private static Double numeric(String text) {
        char first = text.charAt(0);
        if (first != '-' && first != '+' && first != '.' && !Character.isDigit(first)) return null;
        try {
            double parsed = Double.parseDouble(text);
            return Double.isFinite(parsed) ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Object alignTo(Object value, Object other) {
        if (value instanceof Double || !(other instanceof Double)) return value;
        String text = plain(value).trim();
        if (text.isEmpty()) return FALSE;
        Double parsed = numeric(text);
        return parsed == null ? value : parsed;
    }

    public static boolean same(Object left, Object right) {
        if (left instanceof Double a && right instanceof Double b) return a.doubleValue() == b.doubleValue();
        return plain(left).equals(plain(right));
    }

    public static boolean truthy(Object value) {
        if (value instanceof Double d) return d != 0;
        String text = plain(value);
        return !text.isEmpty() && !text.equals("0") && !text.equalsIgnoreCase("false");
    }

    public static Object concat(Object left, Object right) {
        if (left instanceof Double a && right instanceof Double b) return a + b;
        if (left instanceof Component || right instanceof Component) {
            MutableComponent out = Component.empty();
            appendFlat(out, left);
            appendFlat(out, right);
            return out;
        }
        String a = plain(left);
        String b = plain(right);
        if (a.length() + b.length() > MAX_LENGTH) return cap(a + b);
        return a.concat(b);
    }

    private static void appendFlat(MutableComponent out, Object value) {
        if (value instanceof Component c && c.getContents() == PlainTextContents.EMPTY && c.getStyle().isEmpty()) {
            for (Component sibling : c.getSiblings()) out.append(sibling);
        } else {
            out.append(component(value));
        }
    }

    public static String cap(String text) {
        return text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
    }

    public static Pattern pattern(String regex) {
        Pattern hit = PATTERNS.get(regex);
        if (hit != null) return hit;
        Pattern built;
        try {
            built = Pattern.compile(regex);
        } catch (PatternSyntaxException e) {
            built = INVALID;
        }
        if (PATTERNS.size() < PATTERN_CACHE_LIMIT) PATTERNS.putIfAbsent(regex, built);
        return built;
    }
}
