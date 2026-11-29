package dev.overgrown.apoli.gui;

import dev.overgrown.apoli.data.Expression;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

@FunctionalInterface
public interface GuiValues {
    double get(Expression expression);

    default int round(Expression expression) {
        return (int) Math.round(get(expression));
    }

    static GuiValues of(@Nullable Entity entity) {
        return expression -> expression.eval(entity);
    }
}
