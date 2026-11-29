package dev.overgrown.apoli.gui;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.loader.LoadProblems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

public final class GuiTokens {
    public static final String SLIDER = "slider";
    public static final String SLIDER_PREFIX = "slider:";
    public static final String TEXT_PREFIX = "text_box:";
    public static final String PLAYER = "player";
    private static final String OPEN = "$(";

    private GuiTokens() {}

    public static boolean any(String text) {
        return text.contains(OPEN);
    }

    public static String replace(String text, Function<String, @Nullable String> values) {
        int open = text.indexOf(OPEN);
        if (open < 0) return text;
        StringBuilder out = new StringBuilder(text.length());
        int cursor = 0;
        while (open >= 0) {
            int close = close(text, open + OPEN.length());
            if (close < 0) break;
            String value = values.apply(text.substring(open + OPEN.length(), close).trim());
            out.append(text, cursor, open).append(value == null ? text.substring(open, close + 1) : value);
            cursor = close + 1;
            open = text.indexOf(OPEN, cursor);
        }
        return out.append(text, cursor, text.length()).toString();
    }

    private static int close(String text, int from) {
        int depth = 1;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') depth++;
            else if (c == ')' && --depth == 0) return i;
        }
        return -1;
    }

    public static void expressions(Component text, Consumer<Expression> out) {
        if (text.getContents() instanceof TranslatableContents translated) {
            for (Object argument : translated.getArgs()) {
                if (argument instanceof Component nested) expressions(nested, out);
                else if (argument instanceof String literal) scan(literal, out);
            }
        } else {
            text.getContents().visit(chunk -> {
                scan(chunk, out);
                return Optional.empty();
            });
        }
        for (Component sibling : text.getSiblings()) expressions(sibling, out);
    }

    private static void scan(String text, Consumer<Expression> out) {
        replace(text, token -> {
            if (builtIn(token)) return null;
            try {
                out.accept(Expression.of(token));
            } catch (IllegalArgumentException e) {
                String problem = "$(" + token + ") in a GUI text is not an expression, so it is shown as it is: "
                    + e.getMessage();
                if (!LoadProblems.warnInContext(problem)) Apoli.LOGGER.warn("[Apoli] {}", problem);
            }
            return null;
        });
    }

    public static boolean builtIn(String token) {
        return token.equals(SLIDER) || token.equals(PLAYER) || named(token, SLIDER_PREFIX) || named(token, TEXT_PREFIX);
    }

    public static boolean named(String token, String prefix) {
        if (!token.startsWith(prefix) || token.length() == prefix.length()) return false;
        for (int i = prefix.length(); i < token.length(); i++) {
            char c = token.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_' && c != '.') return false;
        }
        return true;
    }
}
