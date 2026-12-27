package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.network.payload.BackpackStateS2C;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerContainerImpl;
import dev.overgrown.apoli.power.builtin.BackpackPower;
import dev.overgrown.apoli.power.builtin.InventoryPower;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OwnBackpacks {
    private static final String STACK = "backpack";
    private static final String BUILT_IN = "apoli_built_in";
    private static final int SAVE_INTERVAL = 20;
    private static final float FILL_STEP = 0.002F;
    private static final int MOST_STACKS_RETURNED = 512;

    private static final class Own {
        private final ResourceLocation power;
        private ItemStack stack;
        private ItemStack saved = ItemStack.EMPTY;
        private int generation = Integer.MIN_VALUE;
        private boolean active;
        private boolean worn;

        private Own(ResourceLocation power, ItemStack stack) {
            this.power = power;
            this.stack = stack;
        }
    }

    private static final class Holder {
        private final Map<ResourceLocation, Own> byPower = new LinkedHashMap<>(2);
        private final Map<String, Own> byName = new HashMap<>(2);
        private Set<String> worn = Set.of();
        private Set<String> carried = Set.of();
        private float fill;
        private boolean changed;
        private boolean refilled;

        private void list() {
            Set<String> wornNames = new LinkedHashSet<>(2);
            Set<String> carriedNames = new LinkedHashSet<>(2);
            for (Map.Entry<String, Own> entry : byName.entrySet()) {
                Own own = entry.getValue();
                if (own.active) (own.worn ? wornNames : carriedNames).add(entry.getKey());
            }
            worn = wornNames;
            carried = carriedNames;
            changed = true;
        }

        private BackpackStateS2C describe(ServerPlayer player, boolean toSelf) {
            List<BackpackStateS2C.Held> held = new ArrayList<>(byPower.size());
            for (Own own : byPower.values()) {
                if (toSelf || own.active && own.worn) {
                    held.add(new BackpackStateS2C.Held(own.power, own.worn, own.active, own.stack.copy()));
                }
            }
            return new BackpackStateS2C(player.getId(), toSelf ? fill : 0F, held);
        }
    }

    private static final Map<UUID, Holder> HOLDERS = new HashMap<>();
    private static int generation;

    private OwnBackpacks() {}

    public static void tick(ServerPlayer player, PowerContainerImpl container, ResourceLocation powerId,
                            BackpackPower.Config cfg, boolean active) {
        Holder holder = HOLDERS.computeIfAbsent(player.getUUID(), id -> new Holder());
        Own own = ensure(player, container, holder, powerId, cfg);
        if (own.active != active) {
            own.active = active;
            holder.list();
        }
        if (active) {
            own.stack.getItem().inventoryTick(own.stack, player.level(), player, own.worn ? -1 : 0, false);
        }
        if (player.server.getTickCount() % SAVE_INTERVAL == 0) save(player, container, holder, own);
    }

    public static void deactivate(ServerPlayer player, ResourceLocation powerId) {
        Holder holder = HOLDERS.get(player.getUUID());
        Own own = holder == null ? null : holder.byPower.get(powerId);
        if (own == null || !own.active) return;
        own.active = false;
        holder.list();
    }

    private static Own ensure(ServerPlayer player, PowerContainerImpl container, Holder holder, ResourceLocation powerId,
                              BackpackPower.Config cfg) {
        Own own = holder.byPower.get(powerId);
        if (own == null) {
            own = new Own(powerId, load(player, container, powerId, cfg));
            holder.byPower.put(powerId, own);
            holder.byName.put(powerId.toString(), own);
        }
        int generation = ApoliPowers.generation();
        if (own.generation != generation) {
            own.generation = generation;
            own.worn = cfg.worn();
            settle(player, own, cfg);
            holder.list();
            save(player, container, holder, own);
        }
        return own;
    }

    private static ItemStack load(ServerPlayer player, PowerContainerImpl container, ResourceLocation powerId,
                                  BackpackPower.Config cfg) {
        CompoundTag stored = container.getAuxNbt(powerId);
        if (stored != null && stored.contains(STACK, Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.parse(player.registryAccess(), stored.getCompound(STACK)).orElse(ItemStack.EMPTY);
            if (SophisticatedAccess.isBackpack(stack)) return stack;
        }
        return new ItemStack(cfg.tier().item());
    }

    private static void save(ServerPlayer player, PowerContainerImpl container, Holder holder, Own own) {
        if (ItemStack.matches(own.saved, own.stack)) return;
        own.saved = own.stack.copy();
        CompoundTag tag = new CompoundTag();
        tag.put(STACK, own.saved.save(player.registryAccess()));
        container.storeAuxNbt(own.power, tag);
        holder.changed = true;
    }

    private static UUID contentsId(ServerPlayer player, ResourceLocation powerId) {
        return UUID.nameUUIDFromBytes((player.getUUID() + "/" + powerId).getBytes(StandardCharsets.UTF_8));
    }

    private static void settle(ServerPlayer player, Own own, BackpackPower.Config cfg) {
        Item item = cfg.tier().item();
        if (own.stack.getItem() != item) own.stack = own.stack.transmuteCopy(item);
        ItemStack stack = own.stack;
        if (!SophisticatedAccess.hasContents(stack)) SophisticatedAccess.setContents(stack, contentsId(player, own.power));

        List<ItemStack> builtIn = builtInStacks(own.power, cfg);
        int slots = Math.max(cfg.slots().orElse(0), SophisticatedAccess.tierSlots(item));
        int upgradeSlots = Math.max(builtIn.size(),
            Math.max(cfg.upgradeSlots().orElse(0), SophisticatedAccess.tierUpgradeSlots(item)));
        if (SophisticatedAccess.storedSlots(stack) != slots || SophisticatedAccess.storedUpgradeSlots(stack) != upgradeSlots
            || !builtIn(stack).equals(ids(builtIn))) {
            refit(player, stack, builtIn, slots, upgradeSlots);
        }

        int main = SophisticatedAccess.mainColor(stack);
        int accent = SophisticatedAccess.accentColor(stack);
        int wantedMain = cfg.mainColor().orElse(main);
        int wantedAccent = cfg.accentColor().orElse(accent);
        if (((main ^ wantedMain) & 0xFFFFFF) != 0 || ((accent ^ wantedAccent) & 0xFFFFFF) != 0) {
            SophisticatedAccess.setColors(stack, wantedMain, wantedAccent);
        }
        if (cfg.title().isPresent()) {
            stack.set(DataComponents.CUSTOM_NAME, StrFill.component(cfg.title().get(), player));
        } else {
            stack.remove(DataComponents.CUSTOM_NAME);
        }
    }

    private static void refit(ServerPlayer player, ItemStack stack, List<ItemStack> builtIn, int slots, int upgradeSlots) {
        closeMenu(player, stack);
        BackpackView before = SophisticatedAccess.contents(stack, true);
        List<ItemStack> fitted = new ArrayList<>(builtIn);
        List<ItemStack> leftover = new ArrayList<>();
        for (ItemStack upgrade : takeUpgrades(stack, builtIn)) {
            (fitted.size() < upgradeSlots ? fitted : leftover).add(upgrade);
        }
        int columns = 0;
        for (ItemStack upgrade : fitted) columns += SophisticatedAccess.columnsTaken(upgrade);
        int usable = Math.max(0, SophisticatedAccess.resize(stack, slots, upgradeSlots, columns));
        for (int slot = usable; slot < before.getContainerSize(); slot++) {
            ItemStack held = before.getItem(slot);
            if (held.isEmpty()) continue;
            leftover.add(held.copy());
            before.setItem(slot, ItemStack.EMPTY);
        }
        SophisticatedAccess.reload(stack);
        BackpackView upgrades = SophisticatedAccess.upgrades(stack);
        for (int slot = 0; slot < fitted.size(); slot++) upgrades.setItem(slot, fitted.get(slot).copy());
        markBuiltIn(stack, ids(builtIn));
        BackpackView after = SophisticatedAccess.contents(stack, true);
        for (ItemStack rest : leftover) giveBack(player, after.insert(-1, rest), Integer.MAX_VALUE);
    }

    private static List<ItemStack> takeUpgrades(ItemStack stack, List<ItemStack> builtIn) {
        BackpackView upgrades = SophisticatedAccess.upgrades(stack);
        int locked = builtIn(stack).size();
        if (locked == 0) {
            while (locked < builtIn.size() && locked < upgrades.getContainerSize()
                && upgrades.getItem(locked).is(builtIn.get(locked).getItem())) locked++;
        }
        List<ItemStack> loose = new ArrayList<>();
        for (int slot = 0; slot < upgrades.getContainerSize(); slot++) {
            ItemStack upgrade = upgrades.getItem(slot);
            if (upgrade.isEmpty()) continue;
            if (slot >= locked) loose.add(upgrade.copy());
            upgrades.setItem(slot, ItemStack.EMPTY);
        }
        return loose;
    }

    private static List<ItemStack> builtInStacks(ResourceLocation powerId, BackpackPower.Config cfg) {
        List<ItemStack> stacks = new ArrayList<>(cfg.upgrades().size());
        for (ResourceLocation id : cfg.upgrades()) {
            Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (item == null) {
                Apoli.LOGGER.warn("[Apoli] Power {} gives its backpack the upgrade '{}', which isn't an item", powerId, id);
                continue;
            }
            stacks.add(new ItemStack(item));
        }
        return stacks;
    }

    private static List<String> ids(List<ItemStack> stacks) {
        List<String> ids = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) ids.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return ids;
    }

    static List<String> builtIn(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(BUILT_IN)) return List.of();
        ListTag list = data.copyTag().getList(BUILT_IN, Tag.TAG_STRING);
        List<String> ids = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) ids.add(list.getString(i));
        return ids;
    }

    private static void markBuiltIn(ItemStack stack, List<String> ids) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (ids.isEmpty()) {
                tag.remove(BUILT_IN);
                return;
            }
            ListTag list = new ListTag();
            for (String id : ids) list.add(StringTag.valueOf(id));
            tag.put(BUILT_IN, list);
        });
    }

    private static void closeMenu(ServerPlayer player, ItemStack stack) {
        ItemStack open = SophisticatedAccess.inMenu(player.containerMenu);
        if (!open.isEmpty() && SophisticatedAccess.same(open, stack)) player.closeContainer();
    }

    private static int giveBack(ServerPlayer player, ItemStack stack, int most) {
        int given = 0;
        while (!stack.isEmpty() && given < most) {
            player.getInventory().placeItemBackInInventory(stack.split(stack.getMaxStackSize()));
            given++;
        }
        return given;
    }

    public static ItemStack stack(LivingEntity entity, ResourceLocation powerId) {
        if (!Backpacks.PRESENT || !(entity instanceof ServerPlayer player)) return ItemStack.EMPTY;
        Holder holder = HOLDERS.get(player.getUUID());
        Own known = holder == null ? null : holder.byPower.get(powerId);
        if (known != null) return known.stack;
        if (!(PowerContainer.of(player) instanceof PowerContainerImpl container)
            || !container.allPowers().contains(powerId)) return ItemStack.EMPTY;
        Power loaded = ApoliPowers.get(powerId);
        if (loaded == null || !(loaded.config() instanceof BackpackPower.Config cfg)) return ItemStack.EMPTY;
        if (holder == null) {
            holder = new Holder();
            HOLDERS.put(player.getUUID(), holder);
        }
        return ensure(player, container, holder, powerId, cfg).stack;
    }

    static ItemStack stack(Player player, String name) {
        Holder holder = HOLDERS.get(player.getUUID());
        Own own = holder == null ? null : holder.byName.get(name);
        return own == null ? ItemStack.EMPTY : own.stack;
    }

    static Set<String> names(Player player, boolean worn) {
        if (HOLDERS.isEmpty()) return Set.of();
        Holder holder = HOLDERS.get(player.getUUID());
        if (holder == null) return Set.of();
        return worn ? holder.worn : holder.carried;
    }

    public static void open(ServerPlayer player, PowerContainerImpl container, ResourceLocation powerId,
                            BackpackPower.Config cfg) {
        Holder holder = HOLDERS.computeIfAbsent(player.getUUID(), id -> new Holder());
        Own own = ensure(player, container, holder, powerId, cfg);
        save(player, container, holder, own);
        send(player, holder);
        Component title = cfg.title().isPresent() ? StrFill.component(cfg.title().get(), player) : own.stack.getHoverName();
        SophisticatedAccess.openOwn(player, powerId.toString(), own.worn, title);
    }

    public static void remove(ServerPlayer player, PowerContainerImpl container, ResourceLocation powerId,
                              BackpackPower.Config cfg) {
        Holder holder = HOLDERS.get(player.getUUID());
        Own own = holder == null ? null : holder.byPower.get(powerId);
        if (own == null && container.getAuxNbt(powerId) == null) return;
        ItemStack stack = own == null ? load(player, container, powerId, cfg) : own.stack;
        closeMenu(player, stack);
        if (own != null) {
            holder.byPower.remove(powerId);
            holder.byName.remove(powerId.toString());
            holder.list();
        }
        container.removeAux(powerId);
        if (!SophisticatedAccess.hasContents(stack)) return;
        if (cfg.recoverable() && !recover(player, stack, builtInStacks(powerId, cfg))) {
            Apoli.LOGGER.warn("[Apoli] The backpack of {} held too much to give back at once. The rest stays stored and "
                + "comes back with the power {}", player.getScoreboardName(), powerId);
            return;
        }
        SophisticatedAccess.deleteContents(stack);
    }

    private static boolean recover(ServerPlayer player, ItemStack stack, List<ItemStack> builtIn) {
        BackpackView contents = SophisticatedAccess.contents(stack, true);
        int left = MOST_STACKS_RETURNED;
        for (int slot = 0; slot < contents.getContainerSize(); slot++) {
            ItemStack held = contents.getItem(slot);
            if (held.isEmpty()) continue;
            if (left <= 0) return false;
            ItemStack rest = held.copy();
            left -= giveBack(player, rest, left);
            contents.setItem(slot, rest.isEmpty() ? ItemStack.EMPTY : rest);
        }
        if (left <= 0) return contents.isEmpty();
        for (ItemStack upgrade : takeUpgrades(stack, builtIn)) giveBack(player, upgrade, Integer.MAX_VALUE);
        return true;
    }

    public static void deathDrops(LivingEntity dead, ResourceLocation powerId, BackpackPower.Config cfg, boolean take,
                                  List<InventoryPower.DeathDrop> out) {
        BackpackView contents = Backpacks.contents(stack(dead, powerId), take);
        if (contents == null) return;
        int left = MOST_STACKS_RETURNED;
        for (int slot = 0; slot < contents.getContainerSize(); slot++) {
            ItemStack held = contents.getItem(slot);
            if (held.isEmpty()) continue;
            if (cfg.dropOnDeathFilter().isPresent()
                && !cfg.dropOnDeathFilter().get().test(new ItemCtx(held, dead.level(), dead))) continue;
            ItemStack rest = held.copy();
            while (!rest.isEmpty() && left > 0) {
                out.add(new InventoryPower.DeathDrop(powerId, slot, rest.split(rest.getMaxStackSize())));
                left--;
            }
            if (take) contents.setItem(slot, rest.isEmpty() ? ItemStack.EMPTY : rest);
            if (left <= 0) return;
        }
    }

    public static ItemStack restore(LivingEntity holder, ResourceLocation powerId, int slot, ItemStack stack) {
        BackpackView contents = Backpacks.contents(stack(holder, powerId), true);
        return contents == null ? stack : contents.insert(slot, stack);
    }

    static void noteFill(ServerPlayer player, float fill) {
        Holder holder = HOLDERS.get(player.getUUID());
        if (holder == null) {
            if (fill == 0F) return;
            holder = new Holder();
            HOLDERS.put(player.getUUID(), holder);
        }
        if (holder.fill == fill || fill != 0F && Math.abs(holder.fill - fill) < FILL_STEP) return;
        holder.fill = fill;
        holder.refilled = true;
    }

    private static void dropUnloaded() {
        for (Holder holder : HOLDERS.values()) {
            boolean dropped = holder.byPower.values().removeIf(own -> {
                Power loaded = ApoliPowers.get(own.power);
                return loaded == null || !(loaded.config() instanceof BackpackPower.Config);
            });
            if (!dropped) continue;
            holder.byName.values().retainAll(holder.byPower.values());
            holder.list();
        }
    }

    static void sendChanges(MinecraftServer server) {
        if (HOLDERS.isEmpty()) return;
        int current = ApoliPowers.generation();
        if (current != generation) {
            generation = current;
            dropUnloaded();
        }
        for (Map.Entry<UUID, Holder> entry : HOLDERS.entrySet()) {
            Holder holder = entry.getValue();
            if (!holder.changed && !holder.refilled) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) send(player, holder);
        }
    }

    private static void send(ServerPlayer player, Holder holder) {
        if (!holder.changed && !holder.refilled || !ApoliNetwork.receivesBackpacks(player)) return;
        ApoliNetwork.sendBackpacks(player, holder.describe(player, true));
        if (holder.changed) ApoliNetwork.broadcastBackpacks(player, holder.describe(player, false));
        holder.changed = false;
        holder.refilled = false;
    }

    static void showTo(ServerPlayer player, ServerPlayer viewer) {
        Holder holder = HOLDERS.get(player.getUUID());
        if (holder != null) ApoliNetwork.sendBackpacks(viewer, holder.describe(player, false));
    }

    static void onPlayerLeave(ServerPlayer player) {
        Holder holder = HOLDERS.remove(player.getUUID());
        if (holder == null || !(PowerContainer.of(player) instanceof PowerContainerImpl container)) return;
        for (Own own : holder.byPower.values()) save(player, container, holder, own);
    }

    static void clear() {
        HOLDERS.clear();
    }
}
