package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public record EnchantmentDefinition(HolderSet<Item> supportedItems, Optional<HolderSet<Item>> primaryItems, int weight, int maxLevel,
                                    Cost minCost, Cost maxCost, int anvilCost, List<EquipmentSlotGroup> slots) {
    public static final MapCodec<EnchantmentDefinition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        RegistryCodecs.homogeneousList(Registries.ITEM).fieldOf("supported_items").forGetter(EnchantmentDefinition::supportedItems),
        LoggedOptionalField.strict("primary_items", RegistryCodecs.homogeneousList(Registries.ITEM)).forGetter(EnchantmentDefinition::primaryItems),
        ExtraCodecs.intRange(1, 1024).fieldOf("weight").forGetter(EnchantmentDefinition::weight),
        ExtraCodecs.intRange(1, 255).fieldOf("max_level").forGetter(EnchantmentDefinition::maxLevel),
        Cost.CODEC.fieldOf("min_cost").forGetter(EnchantmentDefinition::minCost),
        Cost.CODEC.fieldOf("max_cost").forGetter(EnchantmentDefinition::maxCost),
        ExtraCodecs.NON_NEGATIVE_INT.fieldOf("anvil_cost").forGetter(EnchantmentDefinition::anvilCost),
        ExtraCodecs.nonEmptyList(EquipmentSlotGroup.CODEC.listOf()).fieldOf("slots").forGetter(EnchantmentDefinition::slots)
    ).apply(i, EnchantmentDefinition::new));

    public boolean matchingSlot(EquipmentSlot slot) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).test(slot)) return true;
        }
        return false;
    }

    public EquipmentSlot[] equipmentSlots() {
        return java.util.Arrays.stream(EquipmentSlot.values()).filter(this::matchingSlot).toArray(EquipmentSlot[]::new);
    }

    public boolean isSupportedItem(ItemStack stack) {
        return supportedItems.contains(stack.getItemHolder());
    }

    public boolean isPrimaryItem(ItemStack stack) {
        return isSupportedItem(stack) && (primaryItems.isEmpty() || primaryItems.get().contains(stack.getItemHolder()));
    }

    public record Cost(int base, int perLevelAboveFirst) {
        public static final Codec<Cost> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("base").forGetter(Cost::base),
            Codec.INT.fieldOf("per_level_above_first").forGetter(Cost::perLevelAboveFirst)
        ).apply(i, Cost::new));

        public int calculate(int level) {
            return base + perLevelAboveFirst * (level - 1);
        }
    }
}
