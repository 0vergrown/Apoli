package dev.overgrown.apoli.gui;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.TextComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

public record GuiPlacement(Expression x, Expression y, GuiAnchor anchor, Expression width, Expression height,
                           int guiScaleLock, Optional<EntityCondition> condition, List<Component> tooltip,
                           GuiSpace relativeTo) {

    private static final Expression ZERO = Expression.constant(0);

    private static final Codec<List<Component>> LINES = Codec.either(TextComponent.CODEC.listOf(), TextComponent.CODEC)
        .xmap(either -> either.map(Function.identity(), List::of), Either::left);

    public static MapCodec<GuiPlacement> mapCodec(int defaultWidth, int defaultHeight) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("x", Expression.INT_OR_EXPR, ZERO).forGetter(GuiPlacement::x),
            LoggedOptionalField.of("y", Expression.INT_OR_EXPR, ZERO).forGetter(GuiPlacement::y),
            LoggedOptionalField.of("anchor", GuiAnchor.CODEC, GuiAnchor.TOP_LEFT).forGetter(GuiPlacement::anchor),
            LoggedOptionalField.of("width", Expression.INT_OR_EXPR, Expression.constant(defaultWidth))
                .forGetter(GuiPlacement::width),
            LoggedOptionalField.of("height", Expression.INT_OR_EXPR, Expression.constant(defaultHeight))
                .forGetter(GuiPlacement::height),
            LoggedOptionalField.of("gui_scale_lock", ExtraCodecs.NON_NEGATIVE_INT, 0).forGetter(GuiPlacement::guiScaleLock),
            LoggedOptionalField.strict("condition", EntityCondition.CODEC).forGetter(GuiPlacement::condition),
            LoggedOptionalField.of("tooltip", LINES, List.of()).forGetter(GuiPlacement::tooltip),
            LoggedOptionalField.of("relative_to", GuiSpace.CODEC, GuiSpace.PANEL).forGetter(GuiPlacement::relativeTo)
        ).apply(i, GuiPlacement::new));
    }

    public GuiPlacement sized(int width, int height) {
        return new GuiPlacement(x, y, anchor, Expression.constant(width), Expression.constant(height), guiScaleLock,
            condition, tooltip, relativeTo);
    }

    public GuiBox box(GuiValues values) {
        return new GuiBox(values.round(x), values.round(y), anchor, Math.max(0, values.round(width)),
            Math.max(0, values.round(height)), guiScaleLock, relativeTo == GuiSpace.SCREEN);
    }

    public void expressions(Consumer<Expression> out) {
        out.accept(x);
        out.accept(y);
        out.accept(width);
        out.accept(height);
    }
}
