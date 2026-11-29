package dev.overgrown.apoli.client.gui;

import dev.overgrown.apoli.gui.GuiBox;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class GuiSliderWidget extends AbstractWidget {
    private final GuiScreen screen;
    private final GuiMenu menu;
    private final int ordinal;
    private final int element;
    private final GuiElement.Slider slider;
    private boolean dragging;
    private double value;

    public GuiSliderWidget(GuiScreen screen, GuiMenu menu, int ordinal) {
        super(0, 0, 1, 1, Component.empty());
        this.screen = screen;
        this.menu = menu;
        this.ordinal = ordinal;
        this.element = menu.layout().sliderElement(ordinal);
        this.slider = menu.slider(ordinal);
        this.value = menu.sliderValue(ordinal);
    }

    public void place() {
        screen.place(this, menu.box(slider.placement()));
    }

    public void bounds(int x, int y, int width, int height) {
        setX(x);
        setY(y);
        this.width = width;
        this.height = height;
    }

    public void sync() {
        place();
        this.visible = menu.isVisible(element);
        this.active = menu.isEnabled(element);
        if (!dragging) value = menu.sliderValue(ordinal);
        if (dragging && (!visible || !active)) releaseIfDragging();
    }

    public double value() {
        return value;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        GuiBox box = menu.box(slider.placement());
        boolean hovered = dragging || isMouseOver(mouseX, mouseY);
        int x = box.offsetX();
        int y = box.offsetY();
        int width = box.width();
        int height = box.height();
        int handleWidth = Math.min(slider.handleWidth(), width);
        int handleX = x + (int) Math.round(menu.range(ordinal).fraction(value) * (width - handleWidth));
        screen.begin(graphics, box);
        if (slider.background().isPresent()) {
            GuiDraw.texture(graphics, slider.background().get(), x, y, width, height);
        } else {
            GuiDraw.slider(graphics, x, y, width, height, hovered);
        }
        if (slider.handle().isPresent()) {
            GuiDraw.texture(graphics, slider.handle().get(), handleX, y, handleWidth, height);
        } else {
            GuiDraw.handle(graphics, handleX, y, handleWidth, height, hovered && active);
        }
        if (slider.text().isPresent()) {
            Component text = GuiText.resolve(slider.text().get(), screen, value);
            setMessage(text);
            graphics.drawCenteredString(Minecraft.getInstance().font, text, x + width / 2, y + (height - 8) / 2,
                active ? slider.textColor() : 0xA0A0A0);
        }
        screen.end(graphics);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !isMouseOver(mouseX, mouseY)) return false;
        dragging = true;
        follow(mouseX);
        return true;
    }

    public boolean drag(double mouseX) {
        if (!dragging) return false;
        follow(mouseX);
        return true;
    }

    public boolean releaseIfDragging() {
        if (!dragging) return false;
        dragging = false;
        playDownSound(Minecraft.getInstance().getSoundManager());
        screen.sendSlider(ordinal, value, true);
        return true;
    }

    private void follow(double mouseX) {
        GuiBox box = menu.box(slider.placement());
        int handleWidth = Math.min(slider.handleWidth(), box.width());
        double local = screen.localX(box, mouseX) - box.offsetX();
        int track = box.width() - handleWidth;
        double fraction = track <= 0 ? 0.0 : (local - handleWidth / 2.0) / track;
        double next = menu.range(ordinal).valueAt(fraction);
        if (next == value) return;
        value = next;
        menu.setClientSlider(ordinal, value);
        screen.sendSlider(ordinal, value, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
