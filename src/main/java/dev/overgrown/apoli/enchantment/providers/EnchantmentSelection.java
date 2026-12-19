package dev.overgrown.apoli.enchantment.providers;

import dev.overgrown.apoli.enchantment.EnchantmentData;
import dev.overgrown.apoli.enchantment.IdSet;
import dev.overgrown.apoli.power.builtin.ModifyEnchantabilityPower;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class EnchantmentSelection {
    private static final Predicate<Enchantment> UNTREASURED = enchantment -> !enchantment.isTreasureOnly() && enchantment.isDiscoverable();
    private static final Map<ResourceLocation, Predicate<Enchantment>> JAVA_FLAGS = Map.of(
        new ResourceLocation("in_enchanting_table"), UNTREASURED,
        new ResourceLocation("non_treasure"), UNTREASURED,
        new ResourceLocation("on_mob_spawn_equipment"), UNTREASURED,
        new ResourceLocation("on_traded_equipment"), UNTREASURED,
        new ResourceLocation("treasure"), Enchantment::isTreasureOnly,
        new ResourceLocation("on_random_loot"), Enchantment::isDiscoverable,
        new ResourceLocation("tradeable"), Enchantment::isTradeable,
        new ResourceLocation("curse"), Enchantment::isCurse);

    private EnchantmentSelection() {}

    public static List<Holder<Enchantment>> candidates(IdSet<Enchantment> set) {
        List<Holder<Enchantment>> resolved = set.resolve(BuiltInRegistries.ENCHANTMENT);
        Predicate<Enchantment> flags = set.tagKey().map(tag -> JAVA_FLAGS.get(tag.location())).orElse(null);
        if (flags == null) return resolved;
        Set<Enchantment> present = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Holder<Enchantment> holder : resolved) present.add(holder.value());
        List<Holder<Enchantment>> out = null;
        for (Enchantment enchantment : BuiltInRegistries.ENCHANTMENT) {
            if (EnchantmentData.of(enchantment) != null || present.contains(enchantment) || !flags.test(enchantment)) continue;
            if (out == null) out = new ArrayList<>(resolved);
            out.add(BuiltInRegistries.ENCHANTMENT.wrapAsHolder(enchantment));
        }
        return out == null ? resolved : out;
    }

    public static List<EnchantmentInstance> select(RandomSource random, ItemStack stack, int cost, List<Holder<Enchantment>> candidates) {
        List<EnchantmentInstance> list = new ArrayList<>();
        Item item = stack.getItem();
        int value = ModifyEnchantabilityPower.modify(stack, item.getEnchantmentValue());
        if (value <= 0) return list;
        cost += 1 + random.nextInt(value / 4 + 1) + random.nextInt(value / 4 + 1);
        float spread = (random.nextFloat() + random.nextFloat() - 1.0F) * 0.15F;
        cost = Mth.clamp(Math.round(cost + cost * spread), 1, Integer.MAX_VALUE);
        List<EnchantmentInstance> available = available(cost, stack, candidates);
        if (!available.isEmpty()) {
            WeightedRandom.getRandomItem(random, available).ifPresent(list::add);
            while (random.nextInt(50) <= cost) {
                if (!list.isEmpty()) EnchantmentHelper.filterCompatibleEnchantments(available, Util.lastOf(list));
                if (available.isEmpty()) break;
                WeightedRandom.getRandomItem(random, available).ifPresent(list::add);
                cost /= 2;
            }
        }
        return list;
    }

    public static List<EnchantmentInstance> available(int cost, ItemStack stack, List<Holder<Enchantment>> candidates) {
        List<EnchantmentInstance> list = new ArrayList<>();
        boolean book = stack.is(Items.BOOK);
        for (Holder<Enchantment> holder : candidates) {
            Enchantment enchantment = holder.value();
            if (!book && !isPrimaryItem(enchantment, stack)) continue;
            for (int level = enchantment.getMaxLevel(); level >= enchantment.getMinLevel(); level--) {
                if (cost >= enchantment.getMinCost(level) && cost <= enchantment.getMaxCost(level)) {
                    list.add(new EnchantmentInstance(enchantment, level));
                    break;
                }
            }
        }
        return list;
    }

    public static boolean isPrimaryItem(Enchantment enchantment, ItemStack stack) {
        EnchantmentData data = EnchantmentData.of(enchantment);
        if (data != null) return data.definition().isPrimaryItem(stack);
        return enchantment.category.canEnchant(stack.getItem());
    }
}
