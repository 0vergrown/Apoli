package dev.overgrown.apoli.compat.backpack;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BackpackInserts {
    private static final ItemStack[] NONE = new ItemStack[0];

    public static final class Insert {
        private final ItemStack backpack;
        private final Seen seen;
        private final int slot;

        private Insert(ItemStack backpack, Seen seen, int slot) {
            this.backpack = backpack;
            this.seen = seen;
            this.slot = slot;
        }

        public ItemStack backpack() {
            return backpack;
        }

        public int slot() {
            return slot;
        }

        public void settle(BackpackView contents) {
            contents.commit();
            if (slot < seen.stacks.length) seen.stacks[slot] = contents.getItem(slot).copy();
            if (seen.inventory != null) seen.revision = seen.inventory.apoli$revision();
        }
    }

    private static final class Seen {
        private int tick;
        private @Nullable TrackedInventory inventory;
        private int revision;
        private ItemStack[] stacks = NONE;
    }

    private static final class Gain {
        private final ItemStack sample;
        private int amount;

        private Gain(ItemStack sample) {
            this.sample = sample;
        }
    }

    private static final class Watch {
        private int tick;
        private List<Insert> inserts = List.of();
        private final Map<ItemStack, Seen> seen = new IdentityHashMap<>();
    }

    private static final Map<UUID, Watch> WATCHES = new HashMap<>();

    private BackpackInserts() {}

    public static List<Insert> thisTick(ServerPlayer player) {
        int now = player.server.getTickCount();
        Watch watch = WATCHES.computeIfAbsent(player.getUUID(), id -> new Watch());
        if (watch.tick == now) return watch.inserts;
        if (watch.tick != now - 1) watch.seen.clear();
        watch.tick = now;
        List<Insert> found = new ArrayList<>(0);
        SophisticatedAccess.forEach(player, backpack -> look(watch, backpack, now, found));
        ItemStack open = SophisticatedAccess.inMenu(player.containerMenu);
        if (!open.isEmpty()) look(watch, open, now, found);
        Iterator<Seen> kept = watch.seen.values().iterator();
        while (kept.hasNext()) {
            if (kept.next().tick != now) kept.remove();
        }
        watch.inserts = found.isEmpty() ? List.of() : found;
        return watch.inserts;
    }

    private static void look(Watch watch, ItemStack backpack, int now, List<Insert> found) {
        Seen seen = watch.seen.get(backpack);
        boolean first = seen == null;
        if (first) {
            seen = new Seen();
            watch.seen.put(backpack, seen);
        }
        if (seen.tick == now) return;
        seen.tick = now;
        if (!SophisticatedAccess.hasContents(backpack)) return;
        TrackedInventory inventory = SophisticatedAccess.tracked(backpack);
        if (inventory == null) return;
        int revision = inventory.apoli$revision();
        if (!first && inventory == seen.inventory && revision == seen.revision) return;
        seen.inventory = inventory;
        seen.revision = revision;
        BackpackView contents = SophisticatedAccess.contents(backpack, false);
        if (first) {
            seen.stacks = copy(contents);
        } else {
            compare(backpack, seen, contents, found);
        }
    }

    private static ItemStack[] copy(BackpackView contents) {
        ItemStack[] stacks = new ItemStack[contents.getContainerSize()];
        for (int slot = 0; slot < stacks.length; slot++) stacks[slot] = contents.getItem(slot).copy();
        return stacks;
    }

    private static void compare(ItemStack backpack, Seen seen, BackpackView contents, List<Insert> found) {
        ItemStack[] before = seen.stacks;
        int size = contents.getContainerSize();
        ItemStack[] after = size == before.length ? before : new ItemStack[size];
        List<Gain> gains = new ArrayList<>(2);
        List<int[]> grown = new ArrayList<>(2);
        for (int slot = 0; slot < Math.max(size, before.length); slot++) {
            ItemStack old = slot < before.length ? before[slot] : ItemStack.EMPTY;
            ItemStack now = slot < size ? contents.getItem(slot) : ItemStack.EMPTY;
            if (ItemStack.matches(old, now)) {
                if (after != before && slot < size) after[slot] = old;
                continue;
            }
            boolean same = ItemStack.isSameItemSameComponents(old, now);
            if (!old.isEmpty()) count(gains, old, -old.getCount());
            if (!now.isEmpty()) count(gains, now, now.getCount());
            int more = now.isEmpty() ? 0 : same ? now.getCount() - old.getCount() : now.getCount();
            if (more > 0) grown.add(new int[]{slot, more});
            if (slot < size) after[slot] = now.copy();
        }
        seen.stacks = after;
        for (int i = 0; i < grown.size(); i++) {
            int slot = grown.get(i)[0];
            Gain gain = find(gains, after[slot]);
            if (gain == null || gain.amount <= 0) continue;
            gain.amount -= grown.get(i)[1];
            found.add(new Insert(backpack, seen, slot));
        }
    }

    private static void count(List<Gain> gains, ItemStack stack, int amount) {
        Gain gain = find(gains, stack);
        if (gain == null) {
            gain = new Gain(stack.copy());
            gains.add(gain);
        }
        gain.amount += amount;
    }

    private static @Nullable Gain find(List<Gain> gains, ItemStack stack) {
        for (int i = 0; i < gains.size(); i++) {
            Gain gain = gains.get(i);
            if (ItemStack.isSameItemSameComponents(gain.sample, stack)) return gain;
        }
        return null;
    }

    static void forget(UUID player) {
        WATCHES.remove(player);
    }

    static void clear() {
        WATCHES.clear();
    }
}
