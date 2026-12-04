package dev.overgrown.apoli.client.gui;

import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.gui.Font;
import dev.overgrown.apoli.gui.GuiBox;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public final class GuiButtonWidget extends AbstractWidget {
    private final GuiScreen screen;
    private final GuiMenu menu;
    private final int ordinal;
    private final int element;
    private final GuiElement.Button button;
    private boolean pressed;
    private Component label = Component.empty();

    public GuiButtonWidget(GuiScreen screen, GuiMenu menu, int ordinal) {
        super(0, 0, 1, 1, menu.button(ordinal).text().orElse(Component.empty()));
        this.screen = screen;
        this.menu = menu;
        this.ordinal = ordinal;
        this.element = menu.layout().buttonElement(ordinal);
        this.button = menu.button(ordinal);
    }

    public void place() {
        screen.place(this, menu.box(button.placement()));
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
        this.label = GuiText.resolve(button.text().orElse(Component.empty()), screen);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        GuiBox box = menu.box(button.placement());
        Minecraft minecraft = Minecraft.getInstance();
        boolean hovered = isMouseOver(mouseX, mouseY) || isFocused() && minecraft.getLastInputType().isKeyboard();
        GuiElement.ButtonStyle style = button.style();
        int x = box.offsetX();
        int y = box.offsetY();
        int width = box.width();
        int height = box.height();
        screen.begin(graphics, box);
        Optional<ResourceLocation> texture = pick(hovered);
        if (texture.isEmpty()) {
            GuiDraw.button(graphics, x, y, width, height, active, hovered || pressed);
        } else if (style.textureWidth().isPresent() || style.textureHeight().isPresent()) {
            int sheetWidth = style.textureWidth().orElse(width);
            int sheetHeight = style.textureHeight().orElse(height);
            int drawWidth = Math.min(width, sheetWidth);
            int drawHeight = Math.min(height, sheetHeight);
            GuiDraw.region(graphics, texture.get(), x, y, drawWidth, drawHeight, 0, 0, drawWidth, drawHeight,
                sheetWidth, sheetHeight);
        } else {
            GuiDraw.texture(graphics, texture.get(), x, y, width, height);
        }
        if (button.text().isPresent()) {
            Font font = minecraft.font;
            int textWidth = font.width(label);
            int textX = x + style.textX() + switch (style.textAlign()) {
                case LEFT -> 0;
                case CENTER -> width / 2 - textWidth / 2;
                case RIGHT -> width - textWidth;
            };
            int textY = y + style.textY().orElse((height - 8) / 2);
            int color = !active ? style.disabledTextColor()
                : hovered || pressed ? style.hoverTextColor().orElse(button.textColor()) : button.textColor();
            graphics.drawString(font, label, textX, textY, color, style.textShadow());
        }
        screen.end(graphics);
    }

    private Optional<ResourceLocation> pick(boolean hovered) {
        if (button.texture().isEmpty()) return Optional.empty();
        if (!active) return button.disabledTexture().or(button::texture);
        if (pressed) return button.pressedTexture().or(button::hoverTexture).or(button::texture);
        if (hovered) return button.hoverTexture().or(button::texture);
        return button.texture();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int buttonIndex) {
        if (buttonIndex != 0 || !isMouseOver(mouseX, mouseY)) return false;
        pressed = true;
        playDownSound(Minecraft.getInstance().getSoundManager());
        screen.sendButton(ordinal, false);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!active || !visible || !CommonInputs.selected(keyCode)) return false;
        playDownSound(Minecraft.getInstance().getSoundManager());
        screen.sendButton(ordinal, false);
        screen.sendButton(ordinal, true);
        return true;
    }

    public boolean releaseIfPressed() {
        if (!pressed) return false;
        pressed = false;
        screen.sendButton(ordinal, true);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
