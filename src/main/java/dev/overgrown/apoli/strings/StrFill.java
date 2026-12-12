package dev.overgrown.apoli.strings;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

public final class StrFill {
    private static UnaryOperator<Component> viewer = UnaryOperator.identity();

    private StrFill() {}

    private static @Nullable Level level(@Nullable Entity entity, @Nullable Level level) {
        return level != null ? level : entity == null ? null : entity.level();
    }

    public static String text(String text, @Nullable Entity entity) {
        return text(text, entity, null);
    }

    public static String text(String text, @Nullable Entity entity, @Nullable Level level) {
        if (text == null || !StringExpression.hasTemplate(text)) return text;
        return StringExpression.interpolate(text, entity, level(entity, level));
    }

    public static Optional<String> text(Optional<String> text, @Nullable Entity entity) {
        if (text == null || text.isEmpty() || !StringExpression.hasTemplate(text.get())) return text;
        return Optional.of(StringExpression.interpolate(text.get(), entity, level(entity, null)));
    }

    public static List<String> texts(List<String> texts, @Nullable Entity entity) {
        if (texts == null) return null;
        List<String> out = null;
        for (int i = 0; i < texts.size(); i++) {
            String value = texts.get(i);
            if (!StringExpression.hasTemplate(value)) continue;
            if (out == null) out = new ArrayList<>(texts);
            out.set(i, StringExpression.interpolate(value, entity, level(entity, null)));
        }
        return out == null ? texts : out;
    }

    public static Optional<List<String>> texts(Optional<List<String>> texts, @Nullable Entity entity) {
        if (texts == null || texts.isEmpty()) return texts;
        List<String> filled = texts(texts.get(), entity);
        return filled == texts.get() ? texts : Optional.of(filled);
    }

    public static Component component(Component text, @Nullable Entity entity) {
        if (text == null || !StrInterp.hasTemplate(text)) return text;
        return StringExpression.interpolate(text, entity, level(entity, null));
    }

    public static void setViewer(UnaryOperator<Component> fill) {
        viewer = fill;
    }

    public static Component viewer(Component text) {
        if (text == null || !StrInterp.hasTemplate(text)) return text;
        return viewer.apply(text);
    }

    public static List<Component> viewer(List<Component> texts) {
        List<Component> out = null;
        for (int i = 0; i < texts.size(); i++) {
            Component filled = viewer(texts.get(i));
            if (filled == texts.get(i)) continue;
            if (out == null) out = new ArrayList<>(texts);
            out.set(i, filled);
        }
        return out == null ? texts : out;
    }

    public static Optional<Component> component(Optional<Component> text, @Nullable Entity entity) {
        if (text == null || text.isEmpty() || !StrInterp.hasTemplate(text.get())) return text;
        return Optional.of(StringExpression.interpolate(text.get(), entity, level(entity, null)));
    }
}
