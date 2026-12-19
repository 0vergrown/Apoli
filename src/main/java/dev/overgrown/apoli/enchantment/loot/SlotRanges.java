package dev.overgrown.apoli.enchantment.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;

public final class SlotRanges {
    private SlotRanges() {}

    public record SlotRange(String name, int[] slots) {}

    private static final Map<String, SlotRange> BY_NAME = new HashMap<>();

    static {
        single("contents", 0);
        range("container.", 0, 54);
        range("hotbar.", 0, 9);
        range("inventory.", 9, 27);
        range("enderchest.", 200, 27);
        range("villager.", 300, 8);
        range("horse.", 500, 15);
        single("weapon", 98);
        single("weapon.mainhand", 98);
        single("weapon.offhand", 99);
        group("weapon.*", 98, 99);
        single("armor.head", 103);
        single("armor.chest", 102);
        single("armor.legs", 101);
        single("armor.feet", 100);
        single("armor.body", 401);
        group("armor.*", 103, 102, 101, 100, 401);
        single("horse.saddle", 400);
        single("horse.chest", 499);
        single("player.cursor", 499);
        range("player.crafting.", 500, 4);
    }

    public static final Codec<SlotRange> CODEC = Codec.STRING.comapFlatMap(name -> {
        SlotRange range = BY_NAME.get(name);
        return range == null ? DataResult.error(() -> "Unknown slot range: " + name) : DataResult.success(range);
    }, SlotRange::name);

    private static void single(String name, int slot) {
        BY_NAME.put(name, new SlotRange(name, new int[]{slot}));
    }

    private static void group(String name, int... slots) {
        BY_NAME.put(name, new SlotRange(name, slots));
    }

    private static void range(String prefix, int start, int count) {
        for (int k = 0; k < count; k++) single(prefix + k, start + k);
        BY_NAME.put(prefix + "*", new SlotRange(prefix + "*", IntStream.range(start, start + count).toArray()));
    }
}
