package dev.overgrown.apoli.gui;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.ItemCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.MacroArguments;
import dev.overgrown.apoli.data.expr.ExprContext;
import dev.overgrown.apoli.network.payload.GuiStateS2C;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.builtin.EntitySetPower;
import dev.overgrown.apoli.power.builtin.GuiPower;
import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.strings.StringExpression;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class GuiMenu extends AbstractContainerMenu {
    public static final int SLIDER_RESOLUTION = 30000;
    public static final int PROGRESS_RESOLUTION = 10000;
    public static final int NO_ENTITY = -1;
    private static final int ENTITY_REFRESH_TICKS = 10;
    private static final int SLIDER_CONTEXT = ExprContext.slot("slider");

    private final Player player;
    private final ResourceLocation powerId;
    private final ResourceLocation storageKey;
    private final GuiPower.Config config;
    private final GuiLayout layout;
    private final SimpleContainer container;
    private final int[] data;
    private final double[] sliders;
    private final double[] values;
    private final String[] texts;
    private final Map<Integer, String> staleTexts = new HashMap<>();
    private final Map<String, Component> sentStrings = new HashMap<>();
    private final boolean[] pressed;
    private final long[] readyAt;
    private final int guiSlots;
    @Nullable
    private final ServerPlayer owner;
    @Nullable
    private final PowerContainerImpl holder;
    @Nullable
    private EntitySelector[] selectors;
    @Nullable
    private boolean[] parsed;
    private boolean closing;
    private boolean closed;
    private boolean closeRequested;
    private long lastTick = Long.MIN_VALUE;
    private int entityRefresh;

    private GuiMenu(int id, Inventory inventory, ResourceLocation powerId, ResourceLocation storageKey,
                    GuiPower.Config config, SimpleContainer container, double[] sliders, double[] values, String[] texts,
                    @Nullable ServerPlayer owner, @Nullable PowerContainerImpl holder) {
        super(ApoliMenus.gui(), id);
        this.player = inventory.player;
        this.powerId = powerId;
        this.storageKey = storageKey;
        this.config = config;
        this.layout = config.layout();
        this.container = container;
        this.owner = owner;
        this.holder = holder;
        this.pressed = new boolean[layout.buttonCount()];
        this.readyAt = new long[layout.buttonCount()];
        this.data = new int[layout.dataCount()];
        this.values = Arrays.copyOf(values, layout.valueCount());
        this.texts = new String[layout.textBoxCount()];
        for (int k = 0; k < this.texts.length; k++) this.texts[k] = k < texts.length ? texts[k] : layout.textBox(k).start(owner);
        this.sliders = new double[layout.sliderCount()];
        for (int k = 0; k < this.sliders.length; k++) {
            this.sliders[k] = k < sliders.length ? range(k).snap(sliders[k]) : slider(k).start(this::value);
        }

        int width = config.width();
        int height = config.height();
        for (int k = 0; k < layout.slotCount(); k++) {
            GuiLayout.SlotDef def = layout.slot(k);
            GuiBox box = box(layout.element(def.element()).placement());
            addSlot(new GuiSlot(this, container, k, box.left(width) + def.x(), box.top(height) + def.y(), def));
        }
        this.guiSlots = layout.slotCount();
        if (config.showInventory()) {
            int left = inventoryLeft(config);
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 9; column++) {
                    addSlot(new Slot(inventory, column + row * 9 + 9, left + column * 18, inventoryTop(config) + row * 18));
                }
            }
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column, left + column * 18, hotbarTop(config)));
            }
        }

        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return data[index];
            }

            @Override
            public void set(int index, int value) {
                data[index] = value;
                if (GuiMenu.this.owner == null) receive(index, value);
            }

            @Override
            public int getCount() {
                return data.length;
            }
        });

        if (owner != null) {
            for (int k = 0; k < this.sliders.length; k++) data[layout.sliderIndex(k)] = encodeSlider(k);
            refresh(true);
            if (config.memory()) container.addListener(changed -> persist());
        }
    }

    public static GuiMenu server(int id, Inventory inventory, ResourceLocation powerId, GuiPower.Config config,
                                 ResourceLocation storageKey, GuiStorage.State state, ServerPlayer owner,
                                 PowerContainerImpl holder) {
        return new GuiMenu(id, inventory, powerId, storageKey, config, state.items(), state.sliders(),
            config.layout().evaluate(owner), state.texts(), owner, holder);
    }

    public static GuiMenu client(int id, Inventory inventory, GuiOpenData data) {
        GuiPower.Config config = GuiPower.configOf(data.power());
        if (config == null) config = GuiPower.Config.EMPTY;
        return new GuiMenu(id, inventory, data.power(), GuiPower.storageKey(data.power(), config), config,
            new SimpleContainer(config.layout().slotCount()), data.sliders(), data.values(), data.texts(), null, null);
    }

    public static int inventoryLeft(GuiPower.Config config) {
        return (config.width() - GuiLayout.INVENTORY_WIDTH) / 2 + 8 + config.inventoryX();
    }

    public static int inventoryTop(GuiPower.Config config) {
        return config.height() - 82 + config.inventoryY();
    }

    public static int hotbarTop(GuiPower.Config config) {
        return config.height() - 24 + config.inventoryY();
    }

    public ResourceLocation powerId() {
        return powerId;
    }

    public ResourceLocation storageKey() {
        return storageKey;
    }

    public GuiPower.Config config() {
        return config;
    }

    public GuiLayout layout() {
        return layout;
    }

    public SimpleContainer container() {
        return container;
    }

    public Player player() {
        return player;
    }

    public boolean closing() {
        return closing;
    }

    public void requestClose() {
        closeRequested = true;
    }

    public boolean named(ResourceLocation gui) {
        return storageKey.equals(gui) || powerId.equals(gui);
    }

    public List<GuiSlot> slotsNamed(String id) {
        return Arrays.stream(layout.slotsNamed(id)).mapToObj(this::guiSlot).toList();
    }

    public GuiSlot guiSlot(int index) {
        return (GuiSlot) slots.get(index);
    }

    public double value(Expression expression) {
        if (expression.constantValue().isPresent()) return expression.constantValue().getAsDouble();
        if (owner != null) return expression.eval(owner);
        int index = layout.valueIndex(expression.source());
        return index < 0 ? expression.eval(player) : values[index];
    }

    public GuiBox box(GuiPlacement placement) {
        return placement.box(this::value);
    }

    public GuiElement.Range range(int slider) {
        return slider(slider).range(this::value);
    }

    public String text(int ordinal) {
        return texts[ordinal];
    }

    public Optional<String> text(String id) {
        int ordinal = layout.textBoxOrdinal(id);
        return ordinal < 0 ? Optional.empty() : Optional.of(texts[ordinal]);
    }

    public void setClientText(int ordinal, String text) {
        if (owner == null) texts[ordinal] = text;
    }

    public void applyState(GuiStateS2C state) {
        if (owner != null) return;
        state.values().forEach((index, value) -> {
            if (index >= 0 && index < values.length) values[index] = value;
        });
        state.texts().forEach((ordinal, text) -> {
            if (ordinal >= 0 && ordinal < texts.length) texts[ordinal] = text;
        });
    }

    public void type(int ordinal, String typed, boolean submitted) {
        if (owner == null || closing || ordinal < 0 || ordinal >= texts.length) return;
        int element = layout.textBoxElement(ordinal);
        GuiElement.TextBox box = layout.textBox(ordinal);
        String text = GuiElement.TextBox.clean(typed);
        if (!isVisible(element) || !isEnabled(element) || !box.accepts(text)) {
            staleTexts.put(ordinal, texts[ordinal]);
            return;
        }
        if (!text.equals(typed)) staleTexts.put(ordinal, text);
        if (!text.equals(texts[ordinal])) {
            texts[ordinal] = text;
            persist();
            if (box.onType().isPresent()) runNamed(box.onType().get());
        }
        if (!submitted || closing) return;
        if (box.onSubmit().isPresent()) runNamed(box.onSubmit().get());
        if (!box.clearOnSubmit()) return;
        texts[ordinal] = "";
        staleTexts.put(ordinal, "");
        if (!closed) persist();
    }

    private void sendState() {
        Map<Integer, Double> changed = null;
        for (int k = 0; k < values.length; k++) {
            double now = layout.value(k, owner);
            if (now == values[k]) continue;
            values[k] = now;
            if (changed == null) changed = new HashMap<>();
            changed.put(k, now);
        }
        Map<String, Component> strings = changedStrings();
        if (changed == null && staleTexts.isEmpty() && strings == null) return;
        ApoliNetwork.sendGuiState(owner, new GuiStateS2C(containerId, changed == null ? Map.of() : changed,
            Map.copyOf(staleTexts), strings == null ? Map.of() : strings));
        staleTexts.clear();
    }

    private @Nullable Map<String, Component> changedStrings() {
        Map<String, Component> changed = null;
        for (String source : layout.stringSources()) {
            StringExpression expression = StringExpression.cachedExpression(source);
            Component value;
            if (expression != null) {
                value = expression.evalComponent(owner);
                if (value.equals(sentStrings.get(source))) continue;
            } else {
                if (sentStrings.containsKey(source)) continue;
                value = Component.literal("${" + source + "}");
            }
            sentStrings.put(source, value);
            if (changed == null) changed = new HashMap<>();
            changed.put(source, value);
        }
        return changed;
    }

    public boolean isVisible(int element) {
        return (data[layout.visibleIndex(element)] & (1 << (element & 15))) != 0;
    }

    public boolean isEnabled(int element) {
        return (data[layout.enabledIndex(element)] & (1 << (element & 15))) != 0;
    }

    public float progress(int ordinal) {
        return Mth.clamp((data[layout.progressIndex(ordinal)] & 0xFFFF) / (float) PROGRESS_RESOLUTION, 0.0F, 1.0F);
    }

    public int entityId(int ordinal) {
        int base = layout.entityIndex(ordinal);
        return (data[base] & 0xFFFF) | (data[base + 1] << 16);
    }

    public double sliderValue(int ordinal) {
        return sliders[ordinal];
    }

    public void setClientSlider(int ordinal, double value) {
        if (owner == null && ordinal >= 0 && ordinal < sliders.length) sliders[ordinal] = range(ordinal).snap(value);
    }

    public GuiElement.Slider slider(int ordinal) {
        return (GuiElement.Slider) layout.element(layout.sliderElement(ordinal));
    }

    public GuiElement.Button button(int ordinal) {
        return (GuiElement.Button) layout.element(layout.buttonElement(ordinal));
    }

    private void receive(int index, int value) {
        for (int k = 0; k < sliders.length; k++) {
            if (layout.sliderIndex(k) == index) {
                sliders[k] = range(k).valueAt((value & 0xFFFF) / (double) SLIDER_RESOLUTION);
                return;
            }
        }
    }

    private int encodeSlider(int ordinal) {
        return (int) Math.round(range(ordinal).fraction(sliders[ordinal]) * SLIDER_RESOLUTION);
    }

    @Override
    public void broadcastChanges() {
        if (closed) return;
        if (owner != null) {
            long now = owner.level().getGameTime();
            if (now != lastTick) {
                lastTick = now;
                refresh(false);
                sendState();
                tickPressed();
                if (closed) return;
            }
        }
        super.broadcastChanges();
    }

    private EntityCtx context() {
        return new EntityCtx(owner, owner.level());
    }

    private static boolean passes(Optional<EntityCondition> condition, EntityCtx ctx) {
        return condition.isEmpty() || condition.get().test(ctx);
    }

    private void refresh(boolean entitiesNow) {
        EntityCtx ctx = context();
        int words = layout.words();
        for (int w = 0; w < words * 2; w++) data[w] = 0;
        for (int i = 0; i < layout.size(); i++) {
            GuiElement element = layout.element(i);
            if (!passes(element.placement().condition(), ctx)) continue;
            data[layout.visibleIndex(i)] |= 1 << (i & 15);
            boolean enabled = true;
            if (element instanceof GuiElement.Button button) {
                int ordinal = layout.ordinal(i);
                enabled = (pressed[ordinal] || ready(ordinal)) && passes(button.pressCondition(), ctx);
            } else if (element instanceof GuiElement.Slider slider) {
                enabled = passes(slider.slideCondition(), ctx);
            } else if (element instanceof GuiElement.TextBox box) {
                enabled = passes(box.typingCondition(), ctx);
            }
            if (enabled) data[layout.enabledIndex(i)] |= 1 << (i & 15);
        }
        for (int k = 0; k < sliders.length; k++) {
            double snapped = range(k).snap(sliders[k]);
            if (snapped != sliders[k]) {
                sliders[k] = snapped;
                persist();
            }
            data[layout.sliderIndex(k)] = encodeSlider(k);
        }
        for (int k = 0; k < layout.progressCount(); k++) {
            GuiElement.Image image = (GuiElement.Image) layout.element(layout.progressElement(k));
            double value = image.progress().get().eval(owner);
            double clamped = Double.isFinite(value) ? Mth.clamp(value, 0.0, 1.0) : 0.0;
            if (image.invert()) clamped = 1.0 - clamped;
            data[layout.progressIndex(k)] = (int) Math.round(clamped * PROGRESS_RESOLUTION);
        }
        if (layout.entityCount() > 0 && (entitiesNow || ++entityRefresh >= ENTITY_REFRESH_TICKS)) {
            entityRefresh = 0;
            for (int k = 0; k < layout.entityCount(); k++) {
                int id = resolveEntity(k);
                int base = layout.entityIndex(k);
                data[base] = id & 0xFFFF;
                data[base + 1] = (id >>> 16) & 0xFFFF;
            }
        }
    }

    private int resolveEntity(int ordinal) {
        GuiElement.EntityView view = (GuiElement.EntityView) layout.element(layout.entityElement(ordinal));
        if (view.set().isPresent()) {
            List<UUID> members = EntitySetPower.iterationOrder(owner, view.set().get(), false);
            for (int i = 0; i < members.size(); i++) {
                Entity member = EntitySetPower.resolveEntity(owner.server, members.get(i));
                if (member != null && member.level() == owner.level()) return member.getId();
            }
            return NO_ENTITY;
        }
        EntitySelector selector = selector(ordinal, view);
        if (selector == null) return NO_ENTITY;
        try {
            List<? extends Entity> found = selector.findEntities(
                owner.createCommandSourceStack().withPermission(4).withSuppressedOutput());
            for (int i = 0; i < found.size(); i++) {
                Entity entity = found.get(i);
                if (entity.level() == owner.level()) return entity.getId();
            }
        } catch (CommandSyntaxException ignored) {
            return NO_ENTITY;
        }
        return NO_ENTITY;
    }

    @Nullable
    private EntitySelector selector(int ordinal, GuiElement.EntityView view) {
        if (selectors == null) {
            selectors = new EntitySelector[layout.entityCount()];
            parsed = new boolean[layout.entityCount()];
        }
        if (!parsed[ordinal]) {
            parsed[ordinal] = true;
            String raw = StrFill.text(view.selector().orElse(""), owner);
            try {
                selectors[ordinal] = new EntitySelectorParser(new StringReader(raw), true).parse();
            } catch (CommandSyntaxException e) {
                Apoli.LOGGER.warn("[Apoli] The apoli:entity element in GUI '{}' has a selector that does not parse: \"{}\" ({})",
                    powerId, raw, e.getMessage());
            }
        }
        return selectors[ordinal];
    }

    private void tickPressed() {
        for (int k = 0; k < pressed.length; k++) {
            if (!pressed[k]) continue;
            int element = layout.buttonElement(k);
            if (!isVisible(element) || !isEnabled(element)) {
                release(k);
                continue;
            }
            Optional<EntityAction> action = button(k).whilePressed();
            if (action.isPresent()) runNamed(action.get());
        }
    }

    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (owner == null || clicker != owner) return false;
        int ordinal = id >> 1;
        if (ordinal < 0 || ordinal >= pressed.length) return false;
        if ((id & 1) == 0) {
            press(ordinal);
        } else {
            release(ordinal);
        }
        return true;
    }

    private void press(int ordinal) {
        int element = layout.buttonElement(ordinal);
        if (closing || pressed[ordinal] || !ready(ordinal) || !isVisible(element) || !isEnabled(element)) return;
        pressed[ordinal] = true;
        readyAt[ordinal] = owner.level().getGameTime() + button(ordinal).cooldown().evalInt(owner);
        Optional<EntityAction> action = button(ordinal).onPress();
        if (action.isPresent()) runNamed(action.get());
    }

    private boolean ready(int ordinal) {
        return owner.level().getGameTime() >= readyAt[ordinal];
    }

    private void release(int ordinal) {
        if (!pressed[ordinal]) return;
        pressed[ordinal] = false;
        Optional<EntityAction> action = button(ordinal).onRelease();
        if (action.isPresent()) runNamed(action.get());
    }

    public void slide(int ordinal, double value, boolean released) {
        if (owner == null || closing || ordinal < 0 || ordinal >= sliders.length) return;
        int element = layout.sliderElement(ordinal);
        if (!isVisible(element) || !isEnabled(element)) return;
        GuiElement.Slider slider = slider(ordinal);
        double snapped = range(ordinal).snap(value);
        if (snapped != sliders[ordinal]) {
            sliders[ordinal] = snapped;
            data[layout.sliderIndex(ordinal)] = encodeSlider(ordinal);
            persist();
            if (slider.onSlide().isPresent()) runWithSlider(slider.onSlide().get(), snapped);
        }
        if (released && slider.onRelease().isPresent()) runWithSlider(slider.onRelease().get(), snapped);
    }

    private void runNamed(EntityAction action) {
        CompoundTag named = new CompoundTag();
        for (int k = 0; k < sliders.length; k++) {
            String id = slider(k).id();
            if (!id.isEmpty()) MacroArguments.putNumber(named, GuiTokens.SLIDER_PREFIX + id, sliders[k]);
        }
        for (int k = 0; k < texts.length; k++) {
            String id = layout.textBox(k).id();
            if (!id.isEmpty()) named.putString(GuiTokens.TEXT_PREFIX + id, texts[k]);
        }
        if (named.isEmpty()) {
            PowerCause.run(owner, powerId, () -> action.run(context()));
        } else {
            MacroArguments.runWith(named, () -> PowerCause.run(owner, powerId, () -> action.run(context())));
        }
    }

    private void runWithSlider(EntityAction action, double value) {
        double previous = ExprContext.push(SLIDER_CONTEXT, value);
        try {
            MacroArguments.runWith("slider", value, () -> runNamed(action));
        } finally {
            ExprContext.pop(SLIDER_CONTEXT, previous);
        }
    }

    private void persist() {
        if (holder == null || owner == null || !config.memory()) return;
        holder.setAuxNbt(storageKey, GuiStorage.save(container, sliders, texts, config, owner.registryAccess()));
    }

    @Override
    public void removed(Player viewer) {
        if (closing) return;
        closing = true;
        if (owner != null) {
            for (int k = 0; k < pressed.length; k++) release(k);
        }
        closed = true;
        super.removed(viewer);
        if (owner == null) return;
        if (config.memory()) {
            persist();
            return;
        }
        for (int k = 0; k < layout.slotCount(); k++) {
            if (layout.slot(k).display()) container.setItem(k, ItemStack.EMPTY);
        }
        clearContainer(viewer, container);
    }

    @Override
    public boolean stillValid(Player viewer) {
        return owner == null || !closed && !closeRequested && GuiPower.stillValid(viewer, powerId);
    }

    @Override
    public void clicked(int index, int button, ClickType type, Player clicker) {
        if (index >= 0 && index < guiSlots && (guiSlot(index).display() || !guiSlot(index).isActive())) return;
        super.clicked(index, button, type, clicker);
    }

    @Override
    public ItemStack quickMoveStack(Player mover, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(mover)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < guiSlots) {
            if (slots.size() == guiSlots || !moveItemStackTo(stack, guiSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!insert(stack)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(mover, stack);
        return original;
    }

    private boolean insert(ItemStack stack) {
        int before = stack.getCount();
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < guiSlots && !stack.isEmpty(); k++) {
                GuiSlot slot = guiSlot(k);
                if (slot.hasItem() == (pass == 0) && slot.mayPlace(stack)) slot.safeInsert(stack);
            }
        }
        return stack.getCount() != before;
    }

    public static final class GuiSlot extends Slot {
        private final GuiMenu menu;
        private final GuiLayout.SlotDef def;

        private GuiSlot(GuiMenu menu, Container container, int index, int x, int y, GuiLayout.SlotDef def) {
            super(container, index, x, y);
            this.menu = menu;
            this.def = def;
        }

        public boolean display() {
            return def.display();
        }

        public boolean framed(boolean byDefault) {
            return isActive() && def.rules().background().orElse(byDefault);
        }

        public int capacity(ItemStack stack) {
            return Math.max(1, Math.min(getMaxStackSize(), stack.getMaxStackSize()));
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (def.rules().mode() != GuiElement.SlotMode.INPUT || !isActive()) return false;
            Optional<ItemCondition> condition = def.rules().itemCondition();
            return condition.isEmpty() || condition.get().test(new ItemCtx(stack, menu.player.level(), menu.player));
        }

        @Override
        public boolean mayPickup(Player picker) {
            return !def.display() && isActive();
        }

        @Override
        public int getMaxStackSize() {
            return def.rules().maxStack().orElseGet(super::getMaxStackSize);
        }

        @Override
        public boolean isActive() {
            return menu.isVisible(def.element());
        }
    }
}
