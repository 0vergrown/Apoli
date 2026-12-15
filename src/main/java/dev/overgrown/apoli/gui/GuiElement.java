package dev.overgrown.apoli.gui;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.RecordBuilder;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.data.ColorCodecs;
import dev.overgrown.apoli.data.EquipmentSlot;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ItemStackData;
import dev.overgrown.apoli.data.Nbt;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public sealed interface GuiElement
    permits GuiElement.Image, GuiElement.Text, GuiElement.TextBox, GuiElement.Tooltip, GuiElement.Button,
    GuiElement.Slider, GuiElement.EntityView, GuiElement.SlotView, GuiElement.SlotGrid {

    int WHITE = 0xFFFFFFFF;
    Expression ZERO = Expression.constant(0);

    GuiPlacement placement();

    Kind kind();

    default void expressions(Consumer<Expression> out) {}

    default void texts(Consumer<Component> out) {}

    Codec<GuiElement> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<GuiElement, T>> decode(DynamicOps<T> ops, T input) {
            return ops.getMap(input).flatMap(map -> {
                T rawType = map.get("type");
                if (rawType == null) {
                    return DataResult.error(() -> "A GUI element needs a \"type\": " + Kind.NAMES);
                }
                return ops.getStringValue(rawType).flatMap(Kind::parse)
                    .flatMap(kind -> kind.codec().decode(ops, map).map(element -> Pair.of((GuiElement) element, input)));
            });
        }

        @Override
        public <T> DataResult<T> encode(GuiElement input, DynamicOps<T> ops, T prefix) {
            return input.kind().encode(input, ops, prefix);
        }
    };

    enum Kind {
        IMAGE("image"),
        TEXT("text"),
        TEXT_BOX("text_box"),
        TOOLTIP("tooltip"),
        BUTTON("button"),
        SLIDER("slider"),
        ENTITY("entity"),
        SLOT("slot"),
        SLOT_GRID("slot_grid");

        static final String NAMES = "apoli:image, apoli:text, apoli:text_box, apoli:tooltip, apoli:button, "
            + "apoli:slider, apoli:entity, apoli:slot or apoli:slot_grid";

        private final String name;

        Kind(String name) {
            this.name = name;
        }

        public String id() {
            return "apoli:" + name;
        }

        public MapCodec<? extends GuiElement> codec() {
            return switch (this) {
                case IMAGE -> Image.MAP_CODEC;
                case TEXT -> Text.MAP_CODEC;
                case TEXT_BOX -> TextBox.MAP_CODEC;
                case TOOLTIP -> Tooltip.MAP_CODEC;
                case BUTTON -> Button.MAP_CODEC;
                case SLIDER -> Slider.MAP_CODEC;
                case ENTITY -> EntityView.MAP_CODEC;
                case SLOT -> SlotView.MAP_CODEC;
                case SLOT_GRID -> SlotGrid.MAP_CODEC;
            };
        }

        @SuppressWarnings("unchecked")
        <T> DataResult<T> encode(GuiElement element, DynamicOps<T> ops, T prefix) {
            RecordBuilder<T> builder = ((MapCodec<GuiElement>) codec()).encode(element, ops, ops.mapBuilder());
            builder.add("type", ops.createString(id()));
            return builder.build(prefix);
        }

        static DataResult<Kind> parse(String raw) {
            String path = raw;
            int colon = raw.indexOf(':');
            if (colon >= 0) {
                String namespace = raw.substring(0, colon);
                if (!namespace.equals("apoli") && !namespace.equals("origins") && !namespace.equals("minecraft")) {
                    return DataResult.error(() -> "Unknown GUI element type: " + raw);
                }
                path = raw.substring(colon + 1);
            }
            for (Kind kind : values()) {
                if (kind.name.equals(path)) return DataResult.success(kind);
            }
            return DataResult.error(() -> "Unknown GUI element type: " + raw + ". Use " + NAMES);
        }
    }

    enum ProgressDirection implements StringRepresentable {
        RIGHT("right"),
        LEFT("left"),
        UP("up"),
        DOWN("down");

        public static final Codec<ProgressDirection> CODEC = Codec.STRING.comapFlatMap(ProgressDirection::parse,
            ProgressDirection::getSerializedName);

        private final String name;

        ProgressDirection(String name) {
            this.name = name;
        }

        static DataResult<ProgressDirection> parse(String raw) {
            String key = raw.toLowerCase(Locale.ROOT);
            if (key.equals("horizontal")) return DataResult.success(RIGHT);
            if (key.equals("vertical")) return DataResult.success(UP);
            for (ProgressDirection direction : values()) {
                if (direction.name.equals(key)) return DataResult.success(direction);
            }
            return DataResult.error(() -> "Unknown progress_direction: " + raw
                + ". Use right, left, up or down (horizontal is right, vertical is up)");
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    enum SlotMode implements StringRepresentable {
        INPUT("input"),
        OUTPUT("output"),
        DISPLAY("display");

        public static final Codec<SlotMode> CODEC = StringRepresentable.fromEnum(SlotMode::values);

        private final String name;

        SlotMode(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    record Tint(Expression red, Expression green, Expression blue, Expression alpha) {
        private static final Expression ONE = Expression.constant(1);

        public static final MapCodec<Tint> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("red", Expression.FLOAT_OR_EXPR, ONE).forGetter(Tint::red),
            LoggedOptionalField.of("green", Expression.FLOAT_OR_EXPR, ONE).forGetter(Tint::green),
            LoggedOptionalField.of("blue", Expression.FLOAT_OR_EXPR, ONE).forGetter(Tint::blue),
            LoggedOptionalField.of("alpha", Expression.FLOAT_OR_EXPR, ONE).forGetter(Tint::alpha)
        ).apply(i, Tint::new));

        void expressions(Consumer<Expression> out) {
            out.accept(red);
            out.accept(green);
            out.accept(blue);
            out.accept(alpha);
        }

        public int apply(int argb, GuiValues values) {
            return ColorCodecs.pack(ColorCodecs.red(argb) * (float) values.get(red),
                ColorCodecs.green(argb) * (float) values.get(green), ColorCodecs.blue(argb) * (float) values.get(blue),
                ColorCodecs.alpha(argb) * (float) values.get(alpha));
        }
    }

    record Image(GuiPlacement placement, ResourceLocation texture, Expression u, Expression v,
                 Optional<Integer> textureWidth, Optional<Integer> textureHeight, Tint tint, Optional<Expression> progress, ProgressDirection direction,
                 boolean invert) implements GuiElement {
        public static final MapCodec<Image> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(16, 16).forGetter(Image::placement),
            IdCodecs.ID.fieldOf("texture_location").forGetter(Image::texture),
            LoggedOptionalField.of("u", Expression.INT_OR_EXPR, ZERO).forGetter(Image::u),
            LoggedOptionalField.of("v", Expression.INT_OR_EXPR, ZERO).forGetter(Image::v),
            LoggedOptionalField.of("texture_width", ExtraCodecs.POSITIVE_INT).forGetter(Image::textureWidth),
            LoggedOptionalField.of("texture_height", ExtraCodecs.POSITIVE_INT).forGetter(Image::textureHeight),
            Tint.MAP_CODEC.forGetter(Image::tint),
            LoggedOptionalField.strict("progress", Expression.DOUBLE_OR_EXPR).forGetter(Image::progress),
            LoggedOptionalField.of("progress_direction", ProgressDirection.CODEC, ProgressDirection.RIGHT)
                .forGetter(Image::direction),
            Codec.BOOL.optionalFieldOf("progress_invert", false).forGetter(Image::invert)
        ).apply(i, Image::new));

        @Override
        public Kind kind() {
            return Kind.IMAGE;
        }

        @Override
        public void expressions(Consumer<Expression> out) {
            out.accept(u);
            out.accept(v);
            tint.expressions(out);
        }
    }

    record Text(GuiPlacement placement, Component text, int color, Tint tint, Expression scale, boolean shadow,
                boolean centered)
        implements GuiElement {
        public static final MapCodec<Text> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(0, 0).forGetter(Text::placement),
            TextComponent.CODEC.fieldOf("text").forGetter(Text::text),
            LoggedOptionalField.of("color", ColorCodecs.ARGB, WHITE).forGetter(Text::color),
            Tint.MAP_CODEC.forGetter(Text::tint),
            LoggedOptionalField.of("scale", Expression.FLOAT_OR_EXPR, Tint.ONE).forGetter(Text::scale),
            Codec.BOOL.optionalFieldOf("shadow", true).forGetter(Text::shadow),
            Codec.BOOL.optionalFieldOf("centered", false).forGetter(Text::centered)
        ).apply(i, Text::new));

        @Override
        public Kind kind() {
            return Kind.TEXT;
        }

        @Override
        public void expressions(Consumer<Expression> out) {
            tint.expressions(out);
            out.accept(scale);
        }

        @Override
        public void texts(Consumer<Component> out) {
            out.accept(text);
        }
    }

    record Tooltip(GuiPlacement placement) implements GuiElement {
        public static final MapCodec<Tooltip> MAP_CODEC = GuiPlacement.mapCodec(16, 16).xmap(Tooltip::new, Tooltip::placement);

        @Override
        public Kind kind() {
            return Kind.TOOLTIP;
        }
    }

    record TextBox(GuiPlacement placement, String id, String startText, Optional<Component> hint, int maxLength,
                   Optional<Pattern> filter, int textColor, boolean background, boolean clearOnSubmit,
                   Optional<EntityAction> onType, Optional<EntityAction> onSubmit,
                   Optional<EntityCondition> typingCondition) implements GuiElement {
        public static final int MAX_LENGTH = 256;

        public static final Codec<Pattern> PATTERN = Codec.STRING.comapFlatMap(raw -> {
            try {
                return DataResult.success(Pattern.compile(raw));
            } catch (PatternSyntaxException e) {
                return DataResult.error(() -> "\"" + raw + "\" is not a regular expression: " + e.getDescription());
            }
        }, Pattern::pattern);

        public static final MapCodec<TextBox> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(100, 16).forGetter(TextBox::placement),
            Codec.STRING.optionalFieldOf("id", "").forGetter(TextBox::id),
            Codec.STRING.optionalFieldOf("start_text", "").forGetter(TextBox::startText),
            TextComponent.CODEC.optionalFieldOf("hint").forGetter(TextBox::hint),
            LoggedOptionalField.of("max_length", Codec.intRange(1, MAX_LENGTH), 32).forGetter(TextBox::maxLength),
            LoggedOptionalField.of("filter", PATTERN).forGetter(TextBox::filter),
            LoggedOptionalField.of("text_color", ColorCodecs.ARGB, WHITE).forGetter(TextBox::textColor),
            Codec.BOOL.optionalFieldOf("background", true).forGetter(TextBox::background),
            Codec.BOOL.optionalFieldOf("clear_on_submit", false).forGetter(TextBox::clearOnSubmit),
            LoggedOptionalField.strict("action_on_type", EntityAction.CODEC).forGetter(TextBox::onType),
            LoggedOptionalField.strict("action_on_submit", EntityAction.CODEC).forGetter(TextBox::onSubmit),
            LoggedOptionalField.strict("typing_condition", EntityCondition.CODEC).forGetter(TextBox::typingCondition)
        ).apply(i, TextBox::new));

        @Override
        public Kind kind() {
            return Kind.TEXT_BOX;
        }

        public boolean accepts(String text) {
            return text.length() <= maxLength && (filter.isEmpty() || filter.get().matcher(text).matches());
        }

        public String start(@Nullable Entity owner) {
            String text = owner == null ? startText : StrFill.text(startText, owner);
            return text.length() > maxLength ? text.substring(0, maxLength) : text;
        }

        public String storageKey(int ordinal) {
            return id.isEmpty() ? "#" + ordinal : id;
        }

        public static String clean(String text) {
            StringBuilder out = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c >= ' ' && c != 127 && c != 167) out.append(c);
            }
            return out.toString();
        }
    }

    record ButtonStyle(Optional<Integer> hoverTextColor, int disabledTextColor, boolean textShadow,
                       GuiTextAlign textAlign, int textX, Optional<Integer> textY,
                       Optional<Integer> textureWidth, Optional<Integer> textureHeight) {
        public static final MapCodec<ButtonStyle> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("hover_text_color", ColorCodecs.ARGB).forGetter(ButtonStyle::hoverTextColor),
            LoggedOptionalField.of("disabled_text_color", ColorCodecs.ARGB, 0xFFA0A0A0)
                .forGetter(ButtonStyle::disabledTextColor),
            LoggedOptionalField.of("text_shadow", Codec.BOOL, true).forGetter(ButtonStyle::textShadow),
            LoggedOptionalField.of("text_align", GuiTextAlign.CODEC, GuiTextAlign.CENTER).forGetter(ButtonStyle::textAlign),
            LoggedOptionalField.of("text_x", Codec.INT, 0).forGetter(ButtonStyle::textX),
            LoggedOptionalField.of("text_y", Codec.INT).forGetter(ButtonStyle::textY),
            LoggedOptionalField.of("texture_width", ExtraCodecs.POSITIVE_INT).forGetter(ButtonStyle::textureWidth),
            LoggedOptionalField.of("texture_height", ExtraCodecs.POSITIVE_INT).forGetter(ButtonStyle::textureHeight)
        ).apply(i, ButtonStyle::new));
    }

    record Button(GuiPlacement placement, Optional<ResourceLocation> texture, Optional<ResourceLocation> hoverTexture,
                  Optional<ResourceLocation> pressedTexture, Optional<ResourceLocation> disabledTexture,
                  Optional<Component> text, int textColor, ButtonStyle style, Optional<EntityAction> onPress,
                  Optional<EntityAction> whilePressed, Optional<EntityAction> onRelease,
                  Optional<EntityCondition> pressCondition, Expression cooldown) implements GuiElement {
        public static final MapCodec<Button> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(80, 20).forGetter(Button::placement),
            IdCodecs.ID.optionalFieldOf("texture_location").forGetter(Button::texture),
            IdCodecs.ID.optionalFieldOf("hover_texture_location").forGetter(Button::hoverTexture),
            IdCodecs.ID.optionalFieldOf("pressed_texture_location").forGetter(Button::pressedTexture),
            IdCodecs.ID.optionalFieldOf("disabled_texture_location").forGetter(Button::disabledTexture),
            TextComponent.CODEC.optionalFieldOf("text").forGetter(Button::text),
            LoggedOptionalField.of("text_color", ColorCodecs.ARGB, WHITE).forGetter(Button::textColor),
            ButtonStyle.MAP_CODEC.forGetter(Button::style),
            LoggedOptionalField.strict("action_on_press", EntityAction.CODEC).forGetter(Button::onPress),
            LoggedOptionalField.strict("action_while_pressed", EntityAction.CODEC).forGetter(Button::whilePressed),
            LoggedOptionalField.strict("action_on_release", EntityAction.CODEC).forGetter(Button::onRelease),
            LoggedOptionalField.strict("press_condition", EntityCondition.CODEC).forGetter(Button::pressCondition),
            LoggedOptionalField.of("cooldown", Expression.INT_OR_EXPR, ZERO).forGetter(Button::cooldown)
        ).apply(i, Button::new));

        @Override
        public Kind kind() {
            return Kind.BUTTON;
        }

        @Override
        public void texts(Consumer<Component> out) {
            text.ifPresent(out);
        }
    }

    record Slider(GuiPlacement placement, Optional<ResourceLocation> background, Optional<ResourceLocation> handle,
                  int handleWidth, Expression min, Expression max, Expression step, Optional<Expression> startValue,
                  Optional<Component> text, int textColor, String id, Optional<EntityAction> onSlide,
                  Optional<EntityAction> onRelease, Optional<EntityCondition> slideCondition) implements GuiElement {
        public static final MapCodec<Slider> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(150, 20).forGetter(Slider::placement),
            IdCodecs.ID.optionalFieldOf("background_texture_location").forGetter(Slider::background),
            IdCodecs.ID.optionalFieldOf("slider_texture_location").forGetter(Slider::handle),
            LoggedOptionalField.of("slider_width", ExtraCodecs.POSITIVE_INT, 8).forGetter(Slider::handleWidth),
            LoggedOptionalField.of("min", Expression.DOUBLE_OR_EXPR, ZERO).forGetter(Slider::min),
            LoggedOptionalField.of("max", Expression.DOUBLE_OR_EXPR, Expression.constant(100)).forGetter(Slider::max),
            LoggedOptionalField.of("step", Expression.DOUBLE_OR_EXPR, Expression.constant(1)).forGetter(Slider::step),
            LoggedOptionalField.of("start_value", Expression.DOUBLE_OR_EXPR).forGetter(Slider::startValue),
            TextComponent.CODEC.optionalFieldOf("text").forGetter(Slider::text),
            LoggedOptionalField.of("text_color", ColorCodecs.ARGB, WHITE).forGetter(Slider::textColor),
            Codec.STRING.optionalFieldOf("id", "").forGetter(Slider::id),
            LoggedOptionalField.strict("action_on_slide", EntityAction.CODEC).forGetter(Slider::onSlide),
            LoggedOptionalField.strict("action_on_release", EntityAction.CODEC).forGetter(Slider::onRelease),
            LoggedOptionalField.strict("slide_condition", EntityCondition.CODEC).forGetter(Slider::slideCondition)
        ).apply(i, Slider::new));

        @Override
        public Kind kind() {
            return Kind.SLIDER;
        }

        @Override
        public void expressions(Consumer<Expression> out) {
            out.accept(min);
            out.accept(max);
            out.accept(step);
        }

        @Override
        public void texts(Consumer<Component> out) {
            text.ifPresent(out);
        }

        public Range range(GuiValues values) {
            double low = values.get(min);
            return new Range(low, Math.max(low, values.get(max)), values.get(step));
        }

        public double start(GuiValues values) {
            Range range = range(values);
            return range.snap(startValue.isPresent() ? values.get(startValue.get()) : range.min());
        }

        public String storageKey(int ordinal) {
            return id.isEmpty() ? "#" + ordinal : id;
        }
    }

    record Range(double min, double max, double step) {

        public double snap(double value) {
            if (!Double.isFinite(value)) value = min;
            double clamped = Mth.clamp(value, min, max);
            if (step <= 0.0) return clamped;
            double steps = Math.round((clamped - min) / step);
            return Math.min(min + steps * step, max);
        }

        public double fraction(double value) {
            return max <= min ? 0.0 : Mth.clamp((value - min) / (max - min), 0.0, 1.0);
        }

        public double valueAt(double fraction) {
            return snap(min + Mth.clamp(fraction, 0.0, 1.0) * (max - min));
        }
    }

    record Equipment(EquipmentSlot slot, ItemStack item) {
        public static final Codec<Equipment> CODEC = RecordCodecBuilder.create(i -> i.group(
            EquipmentSlot.CODEC.fieldOf("slot").forGetter(Equipment::slot),
            ItemStackData.CODEC.xmap(ItemStackData::stack, ItemStackData::new).fieldOf("item").forGetter(Equipment::item)
        ).apply(i, Equipment::new));
    }

    record EntityView(GuiPlacement placement, Optional<ResourceLocation> entityType, List<Equipment> equipment,
                      Optional<Nbt> nbt, Optional<String> selector, Optional<ResourceLocation> set,
                      boolean followMouse, Optional<Expression> scale, boolean showScale, Expression fitScale) implements GuiElement {
        public static final MapCodec<EntityView> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(50, 70).forGetter(EntityView::placement),
            IdCodecs.ID.optionalFieldOf("entity_type").forGetter(EntityView::entityType),
            Equipment.CODEC.listOf().optionalFieldOf("equipment", List.of()).forGetter(EntityView::equipment),
            LoggedOptionalField.of("nbt", Nbt.CODEC).forGetter(EntityView::nbt),
            Codec.STRING.optionalFieldOf("selector").forGetter(EntityView::selector),
            IdCodecs.ID.optionalFieldOf("set").forGetter(EntityView::set),
            Codec.BOOL.optionalFieldOf("follow_mouse", true).forGetter(EntityView::followMouse),
            LoggedOptionalField.of("scale", Expression.FLOAT_OR_EXPR).forGetter(EntityView::scale),
            Codec.BOOL.optionalFieldOf("show_scale", false).forGetter(EntityView::showScale),
            LoggedOptionalField.of("fit_scale", Expression.FLOAT_OR_EXPR, Expression.constant(1)).forGetter(EntityView::fitScale)
        ).apply(i, EntityView::new));

        @Override
        public Kind kind() {
            return Kind.ENTITY;
        }

        @Override
        public void expressions(Consumer<Expression> out) {
            scale.ifPresent(out);
            out.accept(fitScale);
        }

        public boolean tracksWorldEntity() {
            return selector.isPresent() || set.isPresent();
        }
    }

    record SlotRules(SlotMode mode, Optional<String> id, Optional<ItemCondition> itemCondition,
                     Optional<Integer> maxStack, Optional<ItemStack> item, Optional<Boolean> background) {
        public static final MapCodec<SlotRules> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("mode", SlotMode.CODEC, SlotMode.INPUT).forGetter(SlotRules::mode),
            Codec.STRING.optionalFieldOf("id").forGetter(SlotRules::id),
            LoggedOptionalField.strict("item_condition", ItemCondition.CODEC).forGetter(SlotRules::itemCondition),
            LoggedOptionalField.of("max_stack", ExtraCodecs.POSITIVE_INT).forGetter(SlotRules::maxStack),
            LoggedOptionalField.of("item", ItemStackData.CODEC.xmap(ItemStackData::stack, ItemStackData::new))
                .forGetter(SlotRules::item),
            Codec.BOOL.optionalFieldOf("background").forGetter(SlotRules::background)
        ).apply(i, SlotRules::new));

        public boolean display() {
            return mode == SlotMode.DISPLAY;
        }
    }

    record SlotView(GuiPlacement placement, SlotRules rules) implements GuiElement {
        public static final MapCodec<SlotView> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            GuiPlacement.mapCodec(18, 18).forGetter(SlotView::placement),
            SlotRules.MAP_CODEC.forGetter(SlotView::rules)
        ).apply(i, SlotView::new));

        @Override
        public Kind kind() {
            return Kind.SLOT;
        }
    }

    record SlotGrid(GuiPlacement placement, int rows, int columns, List<String> visible, boolean trim, int cellSize,
                    SlotRules rules) implements GuiElement {
        public static final MapCodec<SlotGrid> MAP_CODEC = RecordCodecBuilder.<SlotGrid>mapCodec(i -> i.group(
            GuiPlacement.mapCodec(18, 18).forGetter(SlotGrid::placement),
            Codec.intRange(1, 32).fieldOf("rows").forGetter(SlotGrid::rows),
            Codec.intRange(1, 32).fieldOf("columns").forGetter(SlotGrid::columns),
            SingleOrList.of(Codec.STRING).optionalFieldOf("visible", List.of()).forGetter(SlotGrid::visible),
            Codec.BOOL.optionalFieldOf("trim", true).forGetter(SlotGrid::trim),
            LoggedOptionalField.of("cell_size", Codec.intRange(16, 256), 18).forGetter(SlotGrid::cellSize),
            SlotRules.MAP_CODEC.forGetter(SlotGrid::rules)
        ).apply(i, SlotGrid::new)).flatXmap(SlotGrid::validate, DataResult::success);

        public SlotGrid {
            Bounds shown = shown(cells(rows, columns, visible), trim);
            placement = placement.sized(shown.columns() * cellSize, shown.rows() * cellSize);
        }

        public record Bounds(int row, int column, int rows, int columns) {}

        @Override
        public Kind kind() {
            return Kind.SLOT_GRID;
        }

        public boolean[][] cells() {
            return cells(rows, columns, visible);
        }

        public Bounds shown() {
            return shown(cells(), trim);
        }

        private static DataResult<SlotGrid> validate(SlotGrid grid) {
            for (String cell : grid.visible) {
                if (range(cell, grid.rows, grid.columns) == null) {
                    return DataResult.error(() -> "\"" + cell + "\" is not a cell of a grid with " + grid.rows + " rows and "
                        + grid.columns + " columns. Use \"row,column\", counted from 1; either can be a range such as 1-3");
                }
            }
            return DataResult.success(grid);
        }

        private static boolean[][] cells(int rows, int columns, List<String> visible) {
            boolean[][] cells = new boolean[rows][columns];
            if (visible.isEmpty()) {
                for (boolean[] row : cells) Arrays.fill(row, true);
                return cells;
            }
            for (String cell : visible) {
                int[] range = range(cell, rows, columns);
                if (range == null) continue;
                for (int row = range[0]; row <= range[1]; row++) {
                    Arrays.fill(cells[row - 1], range[2] - 1, range[3], true);
                }
            }
            return cells;
        }

        private static Bounds shown(boolean[][] cells, boolean trim) {
            int rows = cells.length;
            int columns = cells[0].length;
            int top = rows;
            int bottom = -1;
            int left = columns;
            int right = -1;
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < columns; column++) {
                    if (!cells[row][column]) continue;
                    top = Math.min(top, row);
                    bottom = Math.max(bottom, row);
                    left = Math.min(left, column);
                    right = Math.max(right, column);
                }
            }
            if (!trim || bottom < 0) return new Bounds(0, 0, rows, columns);
            top = Math.max(0, top - 1);
            left = Math.max(0, left - 1);
            bottom = Math.min(rows - 1, bottom + 1);
            right = Math.min(columns - 1, right + 1);
            return new Bounds(top, left, bottom - top + 1, right - left + 1);
        }

        private static int @Nullable [] range(String cell, int rows, int columns) {
            String[] parts = cell.replace(" ", "").split(",", -1);
            if (parts.length != 2) return null;
            int[] row = span(parts[0]);
            int[] column = span(parts[1]);
            if (row == null || column == null) return null;
            if (row[0] < 1 || row[1] > rows || column[0] < 1 || column[1] > columns) return null;
            return new int[] {row[0], row[1], column[0], column[1]};
        }

        private static int @Nullable [] span(String part) {
            try {
                int dash = part.indexOf('-', 1);
                if (dash < 0) {
                    int value = Integer.parseInt(part);
                    return new int[] {value, value};
                }
                int from = Integer.parseInt(part.substring(0, dash));
                int to = Integer.parseInt(part.substring(dash + 1));
                return new int[] {Math.min(from, to), Math.max(from, to)};
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }
}
