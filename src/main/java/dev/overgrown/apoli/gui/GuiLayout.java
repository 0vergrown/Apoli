package dev.overgrown.apoli.gui;

import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.strings.StrInterp;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class GuiLayout {
    public static final int INVENTORY_WIDTH = 176;
    public static final int SLOT_SIZE = 18;

    public record SlotDef(int element, String id, GuiElement.SlotRules rules, int x, int y) {
        public boolean display() {
            return rules.display();
        }

        public ItemStack displayed() {
            return rules.item().isPresent() ? rules.item().get().copy() : ItemStack.EMPTY;
        }
    }

    public record Grid(int[][] slots) {
        public int rows() {
            return slots.length;
        }

        public int columns() {
            return slots[0].length;
        }
    }

    private final List<GuiElement> elements;
    private final SlotDef[] slots;
    private final Map<String, int[]> slotIds = new HashMap<>();
    private final Map<String, Grid> grids = new HashMap<>();
    private final int[] sliders;
    private final int[] buttons;
    private final int[] textBoxes;
    private final List<Expression> values = new ArrayList<>();
    private final Map<String, Integer> valueIndices = new HashMap<>();
    private final int[] progressImages;
    private final int[] trackedEntities;
    private final int[] ordinals;
    private final int words;
    private final int progressBase;
    private final int sliderBase;
    private final int entityBase;
    private final int dataCount;
    private final String[] stringSources;

    public GuiLayout(List<GuiElement> elements) {
        this.elements = List.copyOf(elements);
        int n = this.elements.size();
        List<SlotDef> slotScratch = new ArrayList<>();
        int[] sliderScratch = new int[n];
        int[] buttonScratch = new int[n];
        int[] textScratch = new int[n];
        int[] progressScratch = new int[n];
        int[] entityScratch = new int[n];
        int sliderCount = 0;
        int buttonCount = 0;
        int textCount = 0;
        int progressCount = 0;
        int entityCount = 0;
        this.ordinals = new int[n];
        Arrays.fill(this.ordinals, -1);
        for (int i = 0; i < n; i++) {
            GuiElement element = this.elements.get(i);
            element.placement().expressions(this::addValue);
            element.expressions(this::addValue);
            element.texts(text -> GuiTokens.expressions(text, this::addValue));
            element.placement().tooltip().forEach(line -> GuiTokens.expressions(line, this::addValue));
            if (element instanceof GuiElement.SlotView view) {
                addSlot(slotScratch, new SlotDef(i, view.rules().id().orElse(""), view.rules(), 1, 1));
            } else if (element instanceof GuiElement.SlotGrid grid) {
                addGrid(slotScratch, i, grid);
            } else if (element instanceof GuiElement.Slider) {
                ordinals[i] = sliderCount;
                sliderScratch[sliderCount++] = i;
            } else if (element instanceof GuiElement.Button) {
                ordinals[i] = buttonCount;
                buttonScratch[buttonCount++] = i;
            } else if (element instanceof GuiElement.TextBox) {
                ordinals[i] = textCount;
                textScratch[textCount++] = i;
            } else if (element instanceof GuiElement.Image image && image.progress().isPresent()) {
                ordinals[i] = progressCount;
                progressScratch[progressCount++] = i;
            } else if (element instanceof GuiElement.EntityView view && view.tracksWorldEntity()) {
                ordinals[i] = entityCount;
                entityScratch[entityCount++] = i;
            }
        }
        this.slots = slotScratch.toArray(new SlotDef[0]);
        this.sliders = Arrays.copyOf(sliderScratch, sliderCount);
        this.buttons = Arrays.copyOf(buttonScratch, buttonCount);
        this.textBoxes = Arrays.copyOf(textScratch, textCount);
        this.progressImages = Arrays.copyOf(progressScratch, progressCount);
        this.trackedEntities = Arrays.copyOf(entityScratch, entityCount);
        this.words = (n + 15) / 16;
        this.progressBase = words * 2;
        this.sliderBase = progressBase + progressCount;
        this.entityBase = sliderBase + sliderCount;
        this.dataCount = entityBase + entityCount * 2;
        this.stringSources = collectStringSources(this.elements);
    }

    private static String[] collectStringSources(List<GuiElement> elements) {
        Set<String> found = new LinkedHashSet<>();
        for (GuiElement element : elements) {
            element.texts(text -> StrInterp.sources(text, found::add));
            for (Component line : element.placement().tooltip()) StrInterp.sources(line, found::add);
            if (element instanceof GuiElement.TextBox box) box.hint().ifPresent(hint -> StrInterp.sources(hint, found::add));
        }
        return found.toArray(new String[0]);
    }

    public String[] stringSources() {
        return stringSources;
    }

    private void addValue(Expression expression) {
        if (expression.constantValue().isEmpty() && valueIndices.putIfAbsent(expression.source(), values.size()) == null) {
            values.add(expression);
        }
    }

    public int valueCount() {
        return values.size();
    }

    public int valueIndex(String source) {
        return valueIndices.getOrDefault(source, -1);
    }

    public double[] evaluate(@Nullable Entity entity) {
        double[] out = new double[values.size()];
        for (int k = 0; k < out.length; k++) out[k] = values.get(k).eval(entity);
        return out;
    }

    public double value(int index, @Nullable Entity entity) {
        return values.get(index).eval(entity);
    }

    public int textBoxCount() {
        return textBoxes.length;
    }

    public int textBoxElement(int ordinal) {
        return textBoxes[ordinal];
    }

    public GuiElement.TextBox textBox(int ordinal) {
        return (GuiElement.TextBox) elements.get(textBoxes[ordinal]);
    }

    public int textBoxOrdinal(String id) {
        for (int k = 0; k < textBoxes.length; k++) {
            if (textBox(k).id().equals(id)) return k;
        }
        return -1;
    }

    private void addSlot(List<SlotDef> out, SlotDef slot) {
        if (!slot.id().isEmpty()) slotIds.putIfAbsent(slot.id(), new int[] {out.size()});
        out.add(slot);
    }

    private void addGrid(List<SlotDef> out, int element, GuiElement.SlotGrid grid) {
        boolean[][] cells = grid.cells();
        GuiElement.SlotGrid.Bounds shown = grid.shown();
        String id = grid.rules().id().orElse("");
        int inset = (grid.cellSize() - 16) / 2;
        int first = out.size();
        int[][] indices = new int[grid.rows()][grid.columns()];
        for (int row = 0; row < grid.rows(); row++) {
            for (int column = 0; column < grid.columns(); column++) {
                indices[row][column] = -1;
                if (!cells[row][column]) continue;
                indices[row][column] = out.size();
                addSlot(out, new SlotDef(element, id.isEmpty() ? "" : id + "[" + (row + 1) + "," + (column + 1) + "]",
                    grid.rules(), (column - shown.column()) * grid.cellSize() + inset,
                    (row - shown.row()) * grid.cellSize() + inset));
            }
        }
        if (id.isEmpty()) return;
        int[] all = new int[out.size() - first];
        for (int k = 0; k < all.length; k++) all[k] = first + k;
        slotIds.putIfAbsent(id, all);
        grids.putIfAbsent(id, new Grid(indices));
    }

    public static @Nullable String duplicateSlotId(List<GuiElement> elements) {
        Set<String> seen = new HashSet<>();
        for (GuiElement element : elements) {
            Optional<String> id = Optional.empty();
            if (element instanceof GuiElement.SlotView view) id = view.rules().id();
            else if (element instanceof GuiElement.SlotGrid grid) id = grid.rules().id();
            if (id.isPresent() && !id.get().isEmpty() && !seen.add(id.get())) return id.get();
        }
        return null;
    }

    public List<GuiElement> elements() {
        return elements;
    }

    public int size() {
        return elements.size();
    }

    public GuiElement element(int index) {
        return elements.get(index);
    }

    public int ordinal(int element) {
        return ordinals[element];
    }

    public int slotCount() {
        return slots.length;
    }

    public SlotDef slot(int index) {
        return slots[index];
    }

    private static final int[] NO_SLOTS = new int[0];

    public int[] slotsNamed(String id) {
        int[] found = slotIds.get(id);
        return found == null ? NO_SLOTS : found;
    }

    public @Nullable Grid grid(String id) {
        return grids.get(id);
    }

    public int sliderCount() {
        return sliders.length;
    }

    public int sliderElement(int ordinal) {
        return sliders[ordinal];
    }

    public int sliderOrdinal(String id) {
        for (int k = 0; k < sliders.length; k++) {
            if (((GuiElement.Slider) elements.get(sliders[k])).id().equals(id)) return k;
        }
        return -1;
    }

    public int buttonCount() {
        return buttons.length;
    }

    public int buttonElement(int ordinal) {
        return buttons[ordinal];
    }

    public int progressCount() {
        return progressImages.length;
    }

    public int progressElement(int ordinal) {
        return progressImages[ordinal];
    }

    public int entityCount() {
        return trackedEntities.length;
    }

    public int entityElement(int ordinal) {
        return trackedEntities[ordinal];
    }

    public int words() {
        return words;
    }

    public int visibleIndex(int element) {
        return element >> 4;
    }

    public int enabledIndex(int element) {
        return words + (element >> 4);
    }

    public int progressIndex(int ordinal) {
        return progressBase + ordinal;
    }

    public int sliderIndex(int ordinal) {
        return sliderBase + ordinal;
    }

    public int entityIndex(int ordinal) {
        return entityBase + ordinal * 2;
    }

    public int dataCount() {
        return dataCount;
    }
}
