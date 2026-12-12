package dev.overgrown.apoli.client.gui;

import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.strings.StrInterp;
import dev.overgrown.apoli.strings.client.ClientGuiStrings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class GuiTextBoxWidget extends EditBox {
    private final GuiScreen screen;
    private final GuiMenu menu;
    private final int ordinal;
    private final int element;
    private final GuiElement.TextBox box;
    private boolean syncing;
    private Component shownHint;

    public GuiTextBoxWidget(GuiScreen screen, Font font, GuiMenu menu, int ordinal) {
        super(font, 0, 0, 1, 1, menu.layout().textBox(ordinal).hint().orElse(Component.empty()));
        this.screen = screen;
        this.menu = menu;
        this.ordinal = ordinal;
        this.element = menu.layout().textBoxElement(ordinal);
        this.box = menu.layout().textBox(ordinal);
        setMaxLength(box.maxLength());
        setBordered(box.background());
        setTextColor(box.textColor());
        box.hint().ifPresent(hint -> setHint(Component.empty().withStyle(ChatFormatting.GRAY).append(hint)));
        place();
        follow(menu.text(ordinal));
        setFilter(text -> syncing || box.accepts(text));
        setResponder(this::typed);
    }

    public void place() {
        screen.place(this, menu.box(box.placement()));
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
        setEditable(active);
        if (isFocused() && (!visible || !active)) screen.setFocused(null);
        if (!getValue().equals(menu.text(ordinal))) follow(menu.text(ordinal));
    }

    private void follow(String text) {
        syncing = true;
        setValue(text);
        syncing = false;
    }

    private void typed(String text) {
        if (syncing) return;
        menu.setClientText(ordinal, text);
        screen.sendText(ordinal, text, false);
    }

    public void submit() {
        if (active) screen.sendText(ordinal, getValue(), true);
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    public void draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (box.hint().isPresent() && StrInterp.hasTemplate(box.hint().get())) {
            Component filled = ClientGuiStrings.substitute(box.hint().get(), menu.containerId);
            if (filled != shownHint) {
                shownHint = filled;
                setHint(Component.empty().withStyle(ChatFormatting.GRAY).append(filled));
            }
        }
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }
}
