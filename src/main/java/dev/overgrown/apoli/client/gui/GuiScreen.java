package dev.overgrown.apoli.client.gui;

import net.minecraft.client.gui.components.AbstractWidget;
import dev.overgrown.apoli.data.ColorCodecs;
import dev.overgrown.apoli.gui.GuiBox;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiLayout;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.gui.GuiValues;
import dev.overgrown.apoli.mixin.item.SlotPositionAccessor;
import dev.overgrown.apoli.power.builtin.GuiPower;
import dev.overgrown.apoli.strings.client.ClientGuiStrings;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Environment(EnvType.CLIENT)
public class GuiScreen extends AbstractContainerScreen<GuiMenu> {
    private static final int LABEL_COLOR = 0x404040;
    private static final int INVENTORY_PANEL = 97;
    private static final int TOOLTIP_WIDTH = 200;
    private static final float MIN_TEXT_ALPHA = 0.02F;
    private static final float MIN_TEXT_SCALE = 0.01F;
    private static final float ENTITY_FILL = 0.75F;

    private final GuiPower.Config config;
    private final GuiLayout layout;
    private final boolean hasTitle;
    private final GuiButtonWidget[] buttons;
    private final GuiSliderWidget[] sliders;
    private final GuiTextBoxWidget[] textBoxes;
    private final Int2ObjectOpenHashMap<Optional<LivingEntity>> dummies = new Int2ObjectOpenHashMap<>();

    public GuiScreen(GuiMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.config = menu.config();
        this.layout = menu.layout();
        this.hasTitle = !title.getString().isEmpty();
        this.imageWidth = config.width();
        this.imageHeight = config.height();
        this.inventoryLabelX = GuiMenu.inventoryLeft(config);
        this.inventoryLabelY = GuiMenu.inventoryTop(config) - 12;
        this.buttons = new GuiButtonWidget[layout.buttonCount()];
        this.sliders = new GuiSliderWidget[layout.sliderCount()];
        this.textBoxes = new GuiTextBoxWidget[layout.textBoxCount()];
    }

    @Override
    protected void init() {
        super.init();
        for (int k = 0; k < buttons.length; k++) {
            buttons[k] = new GuiButtonWidget(this, menu, k);
            buttons[k].place();
            addRenderableWidget(buttons[k]);
        }
        for (int k = 0; k < sliders.length; k++) {
            sliders[k] = new GuiSliderWidget(this, menu, k);
            sliders[k].place();
            addRenderableWidget(sliders[k]);
        }
        for (int k = 0; k < textBoxes.length; k++) {
            textBoxes[k] = new GuiTextBoxWidget(this, font, menu, k);
            addRenderableWidget(textBoxes[k]);
        }
    }

    public float scaleOf(GuiBox box) {
        if (box.guiScaleLock() <= 0 || minecraft == null) return 1.0F;
        return (float) (box.guiScaleLock() / minecraft.getWindow().getGuiScale());
    }

    public int anchorX(GuiBox box) {
        return box.screen() ? box.anchorX(width) : leftPos + box.anchorX(imageWidth);
    }

    public int anchorY(GuiBox box) {
        return box.screen() ? box.anchorY(height) : topPos + box.anchorY(imageHeight);
    }

    public double localX(GuiBox box, double mouseX) {
        return (mouseX - anchorX(box)) / scaleOf(box);
    }

    public void place(GuiButtonWidget widget, GuiBox box) {
        float scale = scaleOf(box);
        widget.bounds(screenX(box, scale), screenY(box, scale), screenWidth(box, scale), screenHeight(box, scale));
    }

    public void place(GuiSliderWidget widget, GuiBox box) {
        float scale = scaleOf(box);
        widget.bounds(screenX(box, scale), screenY(box, scale), screenWidth(box, scale), screenHeight(box, scale));
    }

    public void place(GuiTextBoxWidget widget, GuiBox box) {
        float scale = scaleOf(box);
        widget.bounds(screenX(box, scale), screenY(box, scale), screenWidth(box, scale), screenHeight(box, scale));
    }

    private int screenX(GuiBox box, float scale) {
        return anchorX(box) + Math.round(box.offsetX() * scale);
    }

    private int screenY(GuiBox box, float scale) {
        return anchorY(box) + Math.round(box.offsetY() * scale);
    }

    private static int screenWidth(GuiBox box, float scale) {
        return Math.max(1, Math.round(box.width() * scale));
    }

    private static int screenHeight(GuiBox box, float scale) {
        return Math.max(1, Math.round(box.height() * scale));
    }

    public void begin(GuiGraphics graphics, GuiBox box) {
        float scale = scaleOf(box);
        graphics.pose().pushPose();
        graphics.pose().translate(anchorX(box), anchorY(box), 0.0F);
        if (scale != 1.0F) graphics.pose().scale(scale, scale, 1.0F);
    }

    public void end(GuiGraphics graphics) {
        graphics.pose().popPose();
    }

    public double sliderValue(String id) {
        int ordinal = layout.sliderOrdinal(id);
        return ordinal < 0 || sliders[ordinal] == null ? Double.NaN : sliders[ordinal].value();
    }

    public void sendButton(int ordinal, boolean release) {
        if (minecraft == null || minecraft.gameMode == null) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ordinal * 2 + (release ? 1 : 0));
    }

    public void sendText(int ordinal, String text, boolean submitted) {
        GuiNet.text(menu.containerId, ordinal, text, submitted);
    }

    public void sendSlider(int ordinal, double value, boolean released) {
        GuiNet.slider(menu.containerId, ordinal, value, released);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (GuiButtonWidget button : buttons) button.sync();
        for (GuiSliderWidget slider : sliders) slider.sync();
        for (GuiTextBoxWidget textBox : textBoxes) textBox.sync();
        if (getFocused() instanceof AbstractWidget widget && !widget.visible) setFocused(null);
        moveSlots();
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        drawTooltip(graphics, mouseX, mouseY);
    }

    private void moveSlots() {
        for (int k = 0; k < layout.slotCount(); k++) {
            GuiLayout.SlotDef def = layout.slot(k);
            GuiBox box = menu.box(layout.element(def.element()).placement());
            SlotPositionAccessor slot = (SlotPositionAccessor) menu.getSlot(k);
            slot.apoli$setX((box.screen() ? box.left(width) - leftPos : box.left(imageWidth)) + def.x());
            slot.apoli$setY((box.screen() ? box.top(height) - topPos : box.top(imageHeight)) + def.y());
        }
    }

    private void drawTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        for (int i = layout.size() - 1; i >= 0; i--) {
            GuiElement element = layout.element(i);
            if (element.placement().tooltip().isEmpty() || !menu.isVisible(i)) continue;
            GuiBox box = boxOf(element);
            float scale = scaleOf(box);
            int x = screenX(box, scale);
            int y = screenY(box, scale);
            if (mouseX < x || mouseY < y || mouseX >= x + screenWidth(box, scale) || mouseY >= y + screenHeight(box, scale)) {
                continue;
            }
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component line : element.placement().tooltip()) {
                List<FormattedCharSequence> split = font.split(GuiText.resolve(line, this), Math.max(TOOLTIP_WIDTH, width / 2));
                if (split.isEmpty()) lines.add(FormattedCharSequence.EMPTY);
                else lines.addAll(split);
            }
            graphics.renderTooltip(font, lines, mouseX, mouseY);
            return;
        }
    }

    private GuiBox boxOf(GuiElement element) {
        GuiBox box = menu.box(element.placement());
        return element instanceof GuiElement.Text text ? textBox(text, box, linesOf(text, box)) : box;
    }

    private List<FormattedCharSequence> linesOf(GuiElement.Text element, GuiBox box) {
        int width = box.width() > 0 ? Math.max(1, (int) (box.width() / textScale(element))) : Integer.MAX_VALUE;
        return font.split(GuiText.resolve(element.text(), this), width);
    }

    private float textScale(GuiElement.Text element) {
        float scale = (float) menu.value(element.scale());
        return Float.isFinite(scale) ? Math.max(MIN_TEXT_SCALE, scale) : 1.0F;
    }

    private GuiBox textBox(GuiElement.Text element, GuiBox box, List<FormattedCharSequence> lines) {
        float scale = textScale(element);
        int width = box.width();
        if (width <= 0) {
            for (FormattedCharSequence line : lines) width = Math.max(width, Math.round(font.width(line) * scale));
        }
        return box.sized(width, Math.max(box.height(), Math.round(lines.size() * font.lineHeight * scale)));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (config.showVanillaBackground()) GuiDraw.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
        if (config.showInventory()) drawInventory(graphics);
        for (int k = 0; k < layout.slotCount(); k++) {
            GuiMenu.GuiSlot slot = menu.guiSlot(k);
            if (slot.framed(config.showVanillaBackground())) {
                GuiDraw.slotFrame(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
            }
        }
        for (int i = 0; i < layout.size(); i++) {
            if (!menu.isVisible(i)) continue;
            GuiElement element = layout.element(i);
            if (element instanceof GuiElement.Image image) {
                drawImage(graphics, i, image);
            } else if (element instanceof GuiElement.Text text) {
                drawText(graphics, text);
            } else if (element instanceof GuiElement.EntityView view) {
                drawEntity(graphics, i, view, mouseX, mouseY);
            } else if (element instanceof GuiElement.Button) {
                buttons[layout.ordinal(i)].draw(graphics, mouseX, mouseY);
            } else if (element instanceof GuiElement.Slider) {
                sliders[layout.ordinal(i)].draw(graphics, mouseX, mouseY);
            } else if (element instanceof GuiElement.TextBox) {
                textBoxes[layout.ordinal(i)].draw(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    private void drawInventory(GuiGraphics graphics) {
        int left = leftPos + GuiMenu.inventoryLeft(config) - 1;
        int top = topPos + GuiMenu.inventoryTop(config) - 1;
        if (!config.showVanillaBackground()) {
            GuiDraw.panel(graphics, left - 7, top - 14, GuiLayout.INVENTORY_WIDTH, INVENTORY_PANEL);
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                GuiDraw.slotFrame(graphics, left + column * GuiLayout.SLOT_SIZE, top + row * GuiLayout.SLOT_SIZE);
            }
        }
        int hotbar = topPos + GuiMenu.hotbarTop(config) - 1;
        for (int column = 0; column < 9; column++) {
            GuiDraw.slotFrame(graphics, left + column * GuiLayout.SLOT_SIZE, hotbar);
        }
    }

    private void drawImage(GuiGraphics graphics, int element, GuiElement.Image image) {
        GuiBox box = menu.box(image.placement());
        int x = box.offsetX();
        int y = box.offsetY();
        int width = box.width();
        int height = box.height();
        float progress = image.progress().isPresent() ? menu.progress(layout.ordinal(element)) : 1.0F;
        begin(graphics, box);
        if (progress > 0.0F) {
            GuiValues values = menu::value;
            int u = values.round(image.u());
            int v = values.round(image.v());
            int sheetWidth = image.textureWidth().orElse(width);
            int sheetHeight = image.textureHeight().orElse(height);
            int tint = image.tint().apply(GuiElement.WHITE, values);
            graphics.setColor(ColorCodecs.red(tint), ColorCodecs.green(tint), ColorCodecs.blue(tint), ColorCodecs.alpha(tint));
            int across = Math.round(width * progress);
            int down = Math.round(height * progress);
            switch (image.direction()) {
                case RIGHT -> GuiDraw.region(graphics, image.texture(), x, y, across, height,
                    u, v, across, height, sheetWidth, sheetHeight);
                case LEFT -> GuiDraw.region(graphics, image.texture(), x + width - across, y, across, height,
                    u + width - across, v, across, height, sheetWidth, sheetHeight);
                case UP -> GuiDraw.region(graphics, image.texture(), x, y + height - down, width, down,
                    u, v + height - down, width, down, sheetWidth, sheetHeight);
                case DOWN -> GuiDraw.region(graphics, image.texture(), x, y, width, down,
                    u, v, width, down, sheetWidth, sheetHeight);
            }
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        end(graphics);
    }

    private void drawText(GuiGraphics graphics, GuiElement.Text element) {
        int color = element.tint().apply(element.color(), menu::value);
        if (ColorCodecs.alpha(color) < MIN_TEXT_ALPHA) return;
        GuiBox placed = menu.box(element.placement());
        List<FormattedCharSequence> lines = linesOf(element, placed);
        GuiBox box = textBox(element, placed, lines);
        float scale = textScale(element);
        int width = (int) (box.width() / scale);
        int y = Math.max(0, ((int) (box.height() / scale) - lines.size() * font.lineHeight + 1) / 2);
        begin(graphics, box);
        graphics.pose().translate(box.offsetX(), box.offsetY(), 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        for (FormattedCharSequence line : lines) {
            int x = element.centered() ? (width - font.width(line)) / 2 : 0;
            graphics.drawString(font, line, x, y, color, element.shadow());
            y += font.lineHeight;
        }
        end(graphics);
    }

    private void drawEntity(GuiGraphics graphics, int element, GuiElement.EntityView view, int mouseX, int mouseY) {
        LivingEntity entity = entityFor(element, view);
        if (entity == null) return;
        GuiBox box = menu.box(view.placement());
        float scale = scaleOf(box);
        int x = screenX(box, scale);
        int y = screenY(box, scale);
        int width = screenWidth(box, scale);
        int height = screenHeight(box, scale);
        float grown = GuiDraw.grown(entity);
        float size = view.scale().isPresent()
            ? (float) menu.value(view.scale().get()) * scale
            : Math.min(height * ENTITY_FILL / Math.max(entity.getBbHeight() / grown, 0.1F),
                width * ENTITY_FILL / Math.max(entity.getBbWidth() / grown, 0.1F));
        if (view.showScale()) size *= grown / Math.max(0.01F, (float) menu.value(view.fitScale()));
        GuiDraw.entity(graphics, x, y, width, height, Math.max(1, (int) size), entity.getBbHeight() / grown,
            view.followMouse(), mouseX, mouseY, entity);
    }

    @Nullable
    private LivingEntity entityFor(int element, GuiElement.EntityView view) {
        if (minecraft == null || minecraft.level == null) return null;
        if (view.tracksWorldEntity()) {
            int id = menu.entityId(layout.ordinal(element));
            if (id == GuiMenu.NO_ENTITY) return null;
            Entity entity = minecraft.level.getEntity(id);
            return entity instanceof LivingEntity living ? living : null;
        }
        Optional<LivingEntity> dummy = dummies.get(element);
        if (dummy == null) {
            dummy = Optional.ofNullable(createDummy(view));
            dummies.put(element, dummy);
        }
        return dummy.orElse(null);
    }

    @Nullable
    private LivingEntity createDummy(GuiElement.EntityView view) {
        if (view.entityType().isEmpty() || minecraft == null || minecraft.level == null) return null;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(view.entityType().get()).orElse(null);
        if (type == null) return null;
        Entity created;
        if (view.nbt().isPresent()) {
            CompoundTag tag = view.nbt().get().tag().copy();
            tag.putString("id", view.entityType().get().toString());
            created = EntityType.create(tag, minecraft.level).orElse(null);
        } else {
            created = type.create(minecraft.level);
        }
        if (!(created instanceof LivingEntity living)) return null;
        if (view.nbt().isPresent()) {
            living.getAttributes().load(view.nbt().get().tag().getList("Attributes", Tag.TAG_COMPOUND));
            living.refreshDimensions();
        }
        for (GuiElement.Equipment equipment : view.equipment()) {
            living.setItemSlot(equipment.slot().vanilla(), equipment.item().copy());
        }
        return living;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (GuiTextBoxWidget textBox : textBoxes) textBox.tick();
        for (Optional<LivingEntity> dummy : dummies.values()) {
            if (dummy.isPresent()) dummy.get().tickCount++;
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (hasTitle) graphics.drawString(font, ClientGuiStrings.substitute(title, menu.containerId), titleLabelX, titleLabelY, LABEL_COLOR, false);
        if (config.showInventory()) {
            graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL_COLOR, false);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode != GLFW.GLFW_KEY_ESCAPE && getFocused() instanceof GuiTextBoxWidget textBox && textBox.canConsumeInput()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) textBox.submit();
            else textBox.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (getFocused() instanceof GuiTextBoxWidget textBox && !textBox.isMouseOver(mouseX, mouseY)) setFocused(null);
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        for (GuiSliderWidget slider : sliders) {
            if (slider.drag(mouseX)) return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = false;
        for (GuiButtonWidget widget : buttons) handled |= widget.releaseIfPressed();
        for (GuiSliderWidget slider : sliders) handled |= slider.releaseIfDragging();
        if (handled) {
            setDragging(false);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return config.closeable();
    }

    @Override
    public void onClose() {
        if (config.closeable()) super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return config.pauseGame();
    }
}
