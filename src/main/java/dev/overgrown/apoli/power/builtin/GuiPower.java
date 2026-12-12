package dev.overgrown.apoli.power.builtin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Key;
import dev.overgrown.apoli.data.TextComponent;
import dev.overgrown.apoli.gui.ApoliMenus;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiLayout;
import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.gui.GuiOpenData;
import dev.overgrown.apoli.gui.GuiStorage;
import dev.overgrown.apoli.gui.GuiValues;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.PowerType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public final class GuiPower extends PowerType<GuiPower.Config> {
    public static final ResourceLocation CANONICAL = Apoli.id("gui");
    public static final int DEFAULT_WIDTH = 176;
    public static final int DEFAULT_HEIGHT = 166;

    public static final class Config {
        public static final Config EMPTY = new Config(Optional.empty(), Key.DEFAULT_PRIMARY, true, Optional.empty(),
            DEFAULT_WIDTH, DEFAULT_HEIGHT, false, 0, 0, false, false, false, true, List.of());

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.<Config>mapCodec(i -> i.group(
            TextComponent.CODEC.optionalFieldOf("title").forGetter(Config::title),
            Key.CODEC.optionalFieldOf("key", Key.DEFAULT_PRIMARY).forGetter(Config::key),
            Codec.BOOL.optionalFieldOf("open_with_key", true).forGetter(Config::openWithKey),
            IdCodecs.ID.optionalFieldOf("id").forGetter(Config::id),
            LoggedOptionalField.of("width", ExtraCodecs.POSITIVE_INT, DEFAULT_WIDTH).forGetter(Config::width),
            LoggedOptionalField.of("height", ExtraCodecs.POSITIVE_INT, DEFAULT_HEIGHT).forGetter(Config::height),
            Codec.BOOL.optionalFieldOf("show_inventory", true).forGetter(Config::showInventory),
            Codec.INT.optionalFieldOf("inventory_x", 0).forGetter(Config::inventoryX),
            Codec.INT.optionalFieldOf("inventory_y", 0).forGetter(Config::inventoryY),
            Codec.BOOL.optionalFieldOf("show_vanilla_background", false).forGetter(Config::showVanillaBackground),
            Codec.BOOL.optionalFieldOf("memory", true).forGetter(Config::memory),
            Codec.BOOL.optionalFieldOf("pause_game", false).forGetter(Config::pauseGame),
            Codec.BOOL.optionalFieldOf("closeable", true).forGetter(Config::closeable),
            LoggedOptionalField.strict("elements", GuiElement.CODEC.listOf())
                .xmap(elements -> elements.orElse(List.of()), Optional::of).forGetter(Config::elements)
        ).apply(i, Config::new)).flatXmap(Config::validate, DataResult::success);

        private final Optional<Component> title;
        private final Key key;
        private final boolean openWithKey;
        private final Optional<ResourceLocation> id;
        private final int width;
        private final int height;
        private final boolean showInventory;
        private final int inventoryX;
        private final int inventoryY;
        private final boolean showVanillaBackground;
        private final boolean memory;
        private final boolean pauseGame;
        private final boolean closeable;
        private final List<GuiElement> elements;
        private final GuiLayout layout;

        public Config(Optional<Component> title, Key key, boolean openWithKey, Optional<ResourceLocation> id,
                      int width, int height, boolean showInventory, int inventoryX, int inventoryY,
                      boolean showVanillaBackground, boolean memory, boolean pauseGame, boolean closeable,
                      List<GuiElement> elements) {
            this.title = title;
            this.key = key;
            this.openWithKey = openWithKey;
            this.id = id;
            this.width = width;
            this.height = height;
            this.showInventory = showInventory;
            this.inventoryX = inventoryX;
            this.inventoryY = inventoryY;
            this.showVanillaBackground = showVanillaBackground;
            this.memory = memory;
            this.pauseGame = pauseGame;
            this.closeable = closeable;
            this.elements = List.copyOf(elements);
            this.layout = new GuiLayout(this.elements);
        }

        private static DataResult<Config> validate(Config config) {
            String duplicate = GuiLayout.duplicateSlotId(config.elements);
            return duplicate == null ? DataResult.success(config)
                : DataResult.error(() -> "Two slots of the GUI have the id \"" + duplicate + "\"");
        }

        public Optional<Component> title() {
            return title;
        }

        public Key key() {
            return key;
        }

        public boolean openWithKey() {
            return openWithKey;
        }

        public Optional<ResourceLocation> id() {
            return id;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        public boolean showInventory() {
            return showInventory;
        }

        public int inventoryX() {
            return inventoryX;
        }

        public int inventoryY() {
            return inventoryY;
        }

        public boolean showVanillaBackground() {
            return showVanillaBackground;
        }

        public boolean memory() {
            return memory;
        }

        public boolean pauseGame() {
            return pauseGame;
        }

        public boolean closeable() {
            return closeable;
        }

        public List<GuiElement> elements() {
            return elements;
        }

        public GuiLayout layout() {
            return layout;
        }
    }

    @Override
    public MapCodec<Config> configCodec() {
        return Config.CODEC;
    }

    public void open(ResourceLocation powerId, Config cfg, ServerPlayer player, PowerContainerImpl holder) {
        ApoliMenus.open(player, () -> {
            ResourceLocation key = storageKey(powerId, cfg);
            GuiStorage.State state = restore(player, holder, key, cfg);
            Component title = cfg.title().orElse(Component.empty());
            ApoliMenus.openGui(player, title, new GuiOpenData(powerId, state.sliders(), cfg.layout().evaluate(player), state.texts()),
                (id, inventory, opener) -> GuiMenu.server(id, inventory, powerId, cfg, key, state, player, holder));
        });
    }

    private static GuiStorage.State restore(LivingEntity owner, PowerContainerImpl holder, ResourceLocation key, Config cfg) {
        GuiStorage.State state = GuiStorage.load(cfg.memory() ? holder.getAuxNbt(key) : null, cfg, GuiValues.of(owner),
            owner.registryAccess(), owner);
        if (state.homeless().isEmpty()) return state;
        holder.setAuxNbt(key, GuiStorage.save(state.items(), state.sliders(), state.texts(), cfg, owner.registryAccess()));
        for (ItemStack stack : state.homeless()) giveBack(owner, stack);
        return state;
    }

    private static void giveBack(LivingEntity owner, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (owner instanceof ServerPlayer player) player.getInventory().placeItemBackInInventory(stack);
        else owner.spawnAtLocation(stack);
    }

    public static boolean open(ResourceLocation powerId, ServerPlayer player) {
        if (!(PowerContainer.of(player) instanceof PowerContainerImpl impl)) return false;
        if (!impl.hasPower(powerId) || impl.isSuppressed(powerId)) return false;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null || !(loaded.config() instanceof Config cfg)) return false;
        if (loaded.condition().isPresent() && !loaded.condition().get().test(new EntityCtx(player, player.level()))) {
            return false;
        }
        if (!(dev.overgrown.apoli.power.PowerTypeRegistry.get(loaded.typeId()) instanceof GuiPower type)) return false;
        type.open(powerId, cfg, player, impl);
        return true;
    }

    @Override
    public void onRemoved(ResourceLocation powerId, Config cfg, PowerContainer holder, ResourceLocation source) {
        if (holder.allPowers().contains(powerId)) return;
        if (!(holder instanceof PowerContainerImpl impl)) return;
        ResourceLocation key = storageKey(powerId, cfg);
        if (holder.owner() instanceof ServerPlayer player && player.containerMenu instanceof GuiMenu menu
            && menu.storageKey().equals(key)) {
            player.closeContainer();
        }
        if (sharedByAnother(impl, powerId, key)) return;
        CompoundTag stored = impl.getAuxNbt(key);
        if (stored != null && holder.owner() instanceof ServerPlayer player) {
            GuiStorage.State state = GuiStorage.load(stored, cfg, GuiValues.of(player), player.registryAccess(), player);
            for (ItemStack stack : state.takeAll(cfg.layout())) giveBack(player, stack);
        }
        impl.removeAux(key);
    }

    private static boolean sharedByAnother(PowerContainer holder, ResourceLocation powerId, ResourceLocation key) {
        List<ResourceLocation> powers = holder.powersOfType(ApoliIds.GUI);
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation other = powers.get(i);
            if (other.equals(powerId)) continue;
            Config cfg = configOf(other);
            if (cfg != null && storageKey(other, cfg).equals(key)) return true;
        }
        return false;
    }

    public static @Nullable Config configOf(ResourceLocation powerId) {
        Power loaded = ApoliPowers.get(powerId);
        return loaded != null && loaded.config() instanceof Config cfg ? cfg : null;
    }

    public static ResourceLocation storageKey(ResourceLocation powerId, Config cfg) {
        return cfg.id().orElse(powerId);
    }

    public static @Nullable ResourceLocation resolve(@Nullable PowerContainer holder, ResourceLocation ref) {
        if (holder == null || holder.isEmpty()) return null;
        List<ResourceLocation> powers = holder.powersOfType(ApoliIds.GUI);
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            Config cfg = configOf(powerId);
            if (cfg == null) continue;
            if (powerId.equals(ref) || cfg.id().isPresent() && cfg.id().get().equals(ref)) return powerId;
        }
        return null;
    }

    public static @Nullable GuiMenu openMenu(Entity entity, ResourceLocation storageKey) {
        if (entity instanceof Player player && player.containerMenu instanceof GuiMenu menu
            && menu.storageKey().equals(storageKey)) {
            return menu;
        }
        return null;
    }

    public static @Nullable GuiMenu openMenu(Entity entity) {
        return entity instanceof Player player && player.containerMenu instanceof GuiMenu menu ? menu : null;
    }

    public static boolean stillValid(Player player, ResourceLocation powerId) {
        PowerContainer holder = PowerContainer.of(player);
        if (holder == null || !holder.hasPower(powerId) || holder.isSuppressed(powerId)) return false;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null || !(loaded.config() instanceof Config)) return false;
        return loaded.condition().isEmpty() || loaded.condition().get().test(new EntityCtx(player, player.level()));
    }

    public static @Nullable SimpleContainer container(LivingEntity entity, ResourceLocation ref) {
        PowerContainer holder = PowerContainer.of(entity);
        ResourceLocation powerId = resolve(holder, ref);
        if (powerId == null) return null;
        Config cfg = configOf(powerId);
        if (cfg == null) return null;
        ResourceLocation key = storageKey(powerId, cfg);
        GuiMenu live = openMenu(entity, key);
        if (live != null) return live.container();
        if (!(entity.level() instanceof ServerLevel level) || !(holder instanceof PowerContainerImpl impl)) return null;
        if (!cfg.memory()) return new SimpleContainer(cfg.layout().slotCount());
        return restore(entity, impl, key, cfg).items();
    }

    public static boolean saveContainer(LivingEntity entity, ResourceLocation ref, SimpleContainer container) {
        PowerContainer holder = PowerContainer.of(entity);
        ResourceLocation powerId = resolve(holder, ref);
        if (powerId == null) return false;
        Config cfg = configOf(powerId);
        if (cfg == null) return false;
        ResourceLocation key = storageKey(powerId, cfg);
        GuiMenu live = openMenu(entity, key);
        if (live != null && live.container() == container) {
            container.setChanged();
            return true;
        }
        if (!cfg.memory() || !(entity.level() instanceof ServerLevel level) || !(holder instanceof PowerContainerImpl impl)) {
            return true;
        }
        CompoundTag stored = impl.getAuxNbt(key);
        GuiStorage.State state = GuiStorage.load(stored, cfg, GuiValues.of(entity), level.registryAccess(), entity);
        impl.setAuxNbt(key, GuiStorage.save(container, state.sliders(), state.texts(), cfg, level.registryAccess()));
        return true;
    }

    public static OptionalDouble sliderValue(LivingEntity entity, ResourceLocation ref, String sliderId) {
        PowerContainer holder = PowerContainer.of(entity);
        ResourceLocation powerId = resolve(holder, ref);
        if (powerId == null) return OptionalDouble.empty();
        Config cfg = configOf(powerId);
        if (cfg == null) return OptionalDouble.empty();
        int ordinal = cfg.layout().sliderOrdinal(sliderId);
        if (ordinal < 0) return OptionalDouble.empty();
        ResourceLocation key = storageKey(powerId, cfg);
        GuiMenu live = openMenu(entity, key);
        if (live != null) return OptionalDouble.of(live.sliderValue(ordinal));
        GuiElement.Slider slider = (GuiElement.Slider) cfg.layout().element(cfg.layout().sliderElement(ordinal));
        CompoundTag stored = cfg.memory() && holder instanceof PowerContainerImpl impl ? impl.getAuxNbt(key) : null;
        return OptionalDouble.of(GuiStorage.slider(stored, slider, ordinal, GuiValues.of(entity)));
    }

    public static Optional<String> textValue(LivingEntity entity, ResourceLocation ref, String textBoxId) {
        PowerContainer holder = PowerContainer.of(entity);
        ResourceLocation powerId = resolve(holder, ref);
        Config cfg = powerId == null ? null : configOf(powerId);
        if (cfg == null) return Optional.empty();
        int ordinal = cfg.layout().textBoxOrdinal(textBoxId);
        if (ordinal < 0) return Optional.empty();
        ResourceLocation key = storageKey(powerId, cfg);
        GuiMenu live = openMenu(entity, key);
        if (live != null) return live.text(textBoxId);
        CompoundTag stored = cfg.memory() && holder instanceof PowerContainerImpl impl ? impl.getAuxNbt(key) : null;
        return Optional.of(GuiStorage.text(stored, cfg.layout().textBox(ordinal), ordinal, entity));
    }

    public static double openSlider(@Nullable Entity entity, String id) {
        GuiMenu menu = entity == null ? null : openMenu(entity);
        int ordinal = menu == null ? -1 : menu.layout().sliderOrdinal(id);
        return ordinal < 0 ? 0.0 : menu.sliderValue(ordinal);
    }

    public static double openTextNumber(@Nullable Entity entity, String id) {
        GuiMenu menu = entity == null ? null : openMenu(entity);
        return menu == null ? 0.0 : menu.text(id).map(GuiPower::number).orElse(0.0);
    }

    public static double number(String text) {
        try {
            double value = Double.parseDouble(text.trim());
            return Double.isFinite(value) ? value : 0.0;
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
}
