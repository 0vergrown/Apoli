package dev.overgrown.apoli.compat.backpack;

import dev.overgrown.apoli.network.payload.BackpackStateS2C;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class ClientBackpacks {
    private record State(float fill, Map<String, ItemStack> stacks, Set<String> worn, Set<String> carried) {}

    private static final Map<Integer, State> STATES = new HashMap<>();

    private ClientBackpacks() {}

    public static void receive(BackpackStateS2C payload) {
        State known = STATES.get(payload.entityId());
        Map<String, ItemStack> stacks = new HashMap<>();
        Set<String> worn = new LinkedHashSet<>();
        Set<String> carried = new LinkedHashSet<>();
        for (BackpackStateS2C.Held held : payload.held()) {
            String name = held.power().toString();
            ItemStack before = known == null ? null : known.stacks().get(name);
            stacks.put(name, before != null && ItemStack.matches(before, held.stack()) ? before : held.stack());
            if (held.active()) (held.worn() ? worn : carried).add(name);
        }
        STATES.put(payload.entityId(), new State(payload.fill(), stacks, worn, carried));
    }

    public static void clear() {
        STATES.clear();
    }

    static double fill(int entityId) {
        State state = STATES.get(entityId);
        return state == null ? 0 : state.fill();
    }

    static Set<String> names(Player player, boolean worn) {
        if (STATES.isEmpty()) return Set.of();
        State state = STATES.get(player.getId());
        if (state == null) return Set.of();
        return worn ? state.worn() : state.carried();
    }

    static ItemStack stack(Player player, String name) {
        @Nullable State state = STATES.get(player.getId());
        ItemStack stack = state == null ? null : state.stacks().get(name);
        return stack == null ? ItemStack.EMPTY : stack;
    }
}
