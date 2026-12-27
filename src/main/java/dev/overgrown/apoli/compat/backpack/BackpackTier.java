package dev.overgrown.apoli.compat.backpack;

import com.mojang.serialization.Codec;
import dev.overgrown.apoli.codec.SingleOrList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public enum BackpackTier implements StringRepresentable {
    LEATHER("leather", "backpack"),
    COPPER("copper", "copper_backpack"),
    IRON("iron", "iron_backpack"),
    GOLD("gold", "gold_backpack"),
    DIAMOND("diamond", "diamond_backpack"),
    NETHERITE("netherite", "netherite_backpack");

    public static final Codec<BackpackTier> CODEC = StringRepresentable.fromEnum(BackpackTier::values);
    public static final Codec<List<BackpackTier>> ONE_OR_MORE = SingleOrList.of(CODEC);

    private static final BackpackTier[] VALUES = values();

    private final String name;
    private final ResourceLocation itemId;
    private @Nullable Item item;

    BackpackTier(String name, String item) {
        this.name = name;
        this.itemId = ResourceLocation.fromNamespaceAndPath("sophisticatedbackpacks", item);
    }

    public static @Nullable BackpackTier of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Item held = stack.getItem();
        for (BackpackTier tier : VALUES) {
            if (tier.item() == held) return tier;
        }
        return null;
    }

    public Item item() {
        Item known = item;
        if (known != null) return known;
        Item found = BuiltInRegistries.ITEM.get(itemId);
        if (found != Items.AIR) item = found;
        return found;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
