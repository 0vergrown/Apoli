package dev.overgrown.apoli.enchantment.providers;

import dev.overgrown.apoli.enchantment.loot.ModernCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.IdSet;
import dev.overgrown.apoli.enchantment.TypeRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;

import java.util.List;
import java.util.Map;

public interface EnchantmentProvider {
    TypeRegistry<EnchantmentProvider> TYPES = new TypeRegistry<>("enchantment provider", EnchantmentProvider::codec);
    Codec<EnchantmentProvider> CODEC = TYPES.codec();

    MapCodec<? extends EnchantmentProvider> codec();

    void enchant(ItemStack stack, Map<Enchantment, Integer> enchantments, RandomSource random, float specialMultiplier);

    static void bootstrap() {
        TYPES.register(new ResourceLocation("by_cost"), ByCost.CODEC);
        TYPES.register(new ResourceLocation("by_cost_with_difficulty"), ByCostWithDifficulty.CODEC);
        TYPES.register(new ResourceLocation("single"), Single.CODEC);
    }

    static void upgrade(Map<Enchantment, Integer> enchantments, Enchantment enchantment, int level) {
        if (level <= 0) return;
        enchantments.merge(enchantment, Math.min(level, 255), Math::max);
    }

    static void upgradeAll(Map<Enchantment, Integer> enchantments, List<EnchantmentInstance> selected) {
        for (EnchantmentInstance instance : selected) upgrade(enchantments, instance.enchantment, instance.level);
    }

    record ByCost(IdSet<Enchantment> enchantments, IntProvider cost) implements EnchantmentProvider {
        public static final MapCodec<ByCost> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            IdSet.codec(Registries.ENCHANTMENT).fieldOf("enchantments").forGetter(ByCost::enchantments),
            ModernCodecs.flattened(IntProvider.CODEC).fieldOf("cost").forGetter(ByCost::cost)
        ).apply(i, ByCost::new));

        @Override
        public MapCodec<ByCost> codec() {
            return CODEC;
        }

        @Override
        public void enchant(ItemStack stack, Map<Enchantment, Integer> map, RandomSource random, float specialMultiplier) {
            upgradeAll(map, EnchantmentSelection.select(random, stack, cost.sample(random), EnchantmentSelection.candidates(enchantments)));
        }
    }

    record ByCostWithDifficulty(IdSet<Enchantment> enchantments, int minCost, int maxCostSpan) implements EnchantmentProvider {
        public static final MapCodec<ByCostWithDifficulty> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            IdSet.codec(Registries.ENCHANTMENT).fieldOf("enchantments").forGetter(ByCostWithDifficulty::enchantments),
            ExtraCodecs.intRange(1, 10000).fieldOf("min_cost").forGetter(ByCostWithDifficulty::minCost),
            ExtraCodecs.intRange(0, 10000).fieldOf("max_cost_span").forGetter(ByCostWithDifficulty::maxCostSpan)
        ).apply(i, ByCostWithDifficulty::new));

        @Override
        public MapCodec<ByCostWithDifficulty> codec() {
            return CODEC;
        }

        @Override
        public void enchant(ItemStack stack, Map<Enchantment, Integer> map, RandomSource random, float specialMultiplier) {
            int cost = Mth.randomBetweenInclusive(random, minCost, minCost + (int) (specialMultiplier * maxCostSpan));
            upgradeAll(map, EnchantmentSelection.select(random, stack, cost, EnchantmentSelection.candidates(enchantments)));
        }
    }

    record Single(ResourceKey<Enchantment> enchantment, IntProvider level) implements EnchantmentProvider {
        public static final MapCodec<Single> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceKey.codec(Registries.ENCHANTMENT).fieldOf("enchantment").forGetter(Single::enchantment),
            ModernCodecs.flattened(IntProvider.CODEC).fieldOf("level").forGetter(Single::level)
        ).apply(i, Single::new));

        @Override
        public MapCodec<Single> codec() {
            return CODEC;
        }

        @Override
        public void enchant(ItemStack stack, Map<Enchantment, Integer> map, RandomSource random, float specialMultiplier) {
            Enchantment found = BuiltInRegistries.ENCHANTMENT.get(enchantment);
            if (found == null) return;
            upgrade(map, found, Mth.clamp(level.sample(random), found.getMinLevel(), found.getMaxLevel()));
        }
    }
}
