package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.Apoli;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class ModdedGearTags {
    private static final String VANILLA = "minecraft";

    private static final List<Group> GROUPS = List.of(
        new Group("foot_armor", EnchantmentCategory.ARMOR_FEET::canEnchant),
        new Group("leg_armor", EnchantmentCategory.ARMOR_LEGS::canEnchant),
        new Group("chest_armor", EnchantmentCategory.ARMOR_CHEST::canEnchant),
        new Group("head_armor", EnchantmentCategory.ARMOR_HEAD::canEnchant),
        new Group("armor", EnchantmentCategory.ARMOR::canEnchant),
        new Group("sword", EnchantmentCategory.WEAPON::canEnchant),
        new Group("sharp_weapon", item -> item instanceof AxeItem || EnchantmentCategory.WEAPON.canEnchant(item)),
        new Group("mining_loot", EnchantmentCategory.DIGGER::canEnchant),
        new Group("fishing", EnchantmentCategory.FISHING_ROD::canEnchant),
        new Group("trident", EnchantmentCategory.TRIDENT::canEnchant),
        new Group("durability", EnchantmentCategory.BREAKABLE::canEnchant),
        new Group("bow", EnchantmentCategory.BOW::canEnchant),
        new Group("equippable", EnchantmentCategory.WEARABLE::canEnchant),
        new Group("crossbow", EnchantmentCategory.CROSSBOW::canEnchant),
        new Group("vanishing", EnchantmentCategory.VANISHABLE::canEnchant));

    private ModdedGearTags() {}

    private record Group(ResourceLocation tag, Predicate<Item> accepts) {
        private Group(String name, Predicate<Item> accepts) {
            this(Apoli.id("enchantable/" + name), accepts);
        }
    }

    public static void add(Map<ResourceLocation, List<TagLoader.EntryWithSource>> tags) {
        List<List<TagLoader.EntryWithSource>> lists = new ArrayList<>(GROUPS.size());
        for (Group group : GROUPS) lists.add(tags.computeIfAbsent(group.tag(), id -> new ArrayList<>()));
        for (Map.Entry<ResourceKey<Item>, Item> entry : BuiltInRegistries.ITEM.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            if (id.getNamespace().equals(VANILLA)) continue;
            TagLoader.EntryWithSource element = null;
            for (int i = 0; i < GROUPS.size(); i++) {
                if (!GROUPS.get(i).accepts().test(entry.getValue())) continue;
                if (element == null) element = new TagLoader.EntryWithSource(TagEntry.optionalElement(id), Apoli.MOD_ID);
                lists.get(i).add(element);
            }
        }
    }
}
