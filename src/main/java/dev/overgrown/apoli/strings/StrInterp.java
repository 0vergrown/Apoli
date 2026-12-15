package dev.overgrown.apoli.strings;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Function;

public final class StrInterp {
    private static final String OPEN = "${";

    private StrInterp() {}

    public static boolean hasTemplate(Component text) {
        ComponentContents contents = text.getContents();
        if (contents instanceof PlainTextContents plain && plain.text().contains(OPEN)) return true;
        if (contents instanceof TranslatableContents translated && argsHaveTemplate(translated)) return true;
        for (Component sibling : text.getSiblings()) {
            if (hasTemplate(sibling)) return true;
        }
        return false;
    }

    private static boolean argsHaveTemplate(TranslatableContents translated) {
        for (Object arg : translated.getArgs()) {
            if (arg instanceof Component nested && hasTemplate(nested)) return true;
            if (arg instanceof String literal && literal.contains(OPEN)) return true;
        }
        return false;
    }

    public static void sources(Component text, Consumer<String> out) {
        ComponentContents contents = text.getContents();
        if (contents instanceof PlainTextContents plain) {
            sources(plain.text(), out);
        } else if (contents instanceof TranslatableContents translated) {
            for (Object arg : translated.getArgs()) {
                if (arg instanceof Component nested) sources(nested, out);
                else if (arg instanceof String literal) sources(literal, out);
            }
        }
        for (Component sibling : text.getSiblings()) sources(sibling, out);
    }

    public static void sources(String text, Consumer<String> out) {
        int i = text.indexOf(OPEN);
        while (i >= 0) {
            if (i > 0 && text.charAt(i - 1) == '\\') {
                i = text.indexOf(OPEN, i + 2);
                continue;
            }
            int close = StrParser.closeBrace(text, i + 2);
            if (close < 0) return;
            out.accept(text.substring(i + 2, close));
            i = text.indexOf(OPEN, close + 1);
        }
    }

    public static Component rewrite(Component text, Function<String, @Nullable Component> values) {
        if (!hasTemplate(text)) return text;
        ComponentContents contents = text.getContents();
        MutableComponent out;
        if (contents instanceof PlainTextContents plain && plain.text().contains(OPEN)) {
            out = Component.empty();
            fill(out, plain.text(), values);
        } else if (contents instanceof TranslatableContents translated && argsHaveTemplate(translated)) {
            Object[] args = translated.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component nested) {
                    args[i] = rewrite(nested, values);
                } else if (args[i] instanceof String literal && literal.contains(OPEN)) {
                    MutableComponent filled = Component.empty();
                    fill(filled, literal, values);
                    args[i] = filled;
                }
            }
            out = Component.translatableWithFallback(translated.getKey(), translated.getFallback(), args);
        } else {
            out = MutableComponent.create(contents);
        }
        out.setStyle(text.getStyle());
        for (Component sibling : text.getSiblings()) out.append(rewrite(sibling, values));
        return out;
    }

    private static void fill(MutableComponent out, String text, Function<String, @Nullable Component> values) {
        StringBuilder literal = new StringBuilder();
        int i = 0;
        int n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (c == '\\' && text.startsWith(OPEN, i + 1)) {
                literal.append(OPEN);
                i += 3;
                continue;
            }
            if (c == '$' && text.startsWith(OPEN, i)) {
                int close = StrParser.closeBrace(text, i + 2);
                if (close >= 0) {
                    Component value = values.apply(text.substring(i + 2, close));
                    if (value != null) {
                        if (!literal.isEmpty()) {
                            out.append(literal.toString());
                            literal.setLength(0);
                        }
                        out.append(value);
                        i = close + 1;
                        continue;
                    }
                }
            }
            literal.append(c);
            i++;
        }
        if (!literal.isEmpty()) out.append(literal.toString());
    }
}
