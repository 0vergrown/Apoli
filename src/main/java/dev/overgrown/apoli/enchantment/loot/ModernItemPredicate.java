package dev.overgrown.apoli.enchantment.loot;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.brewing.BrewingCodecs;
import dev.overgrown.apoli.brewing.ItemComponentsNbt;
import dev.overgrown.apoli.enchantment.IdSet;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public record ModernItemPredicate(Optional<IdSet<Item>> items, MinMaxBounds.Ints count, Optional<CompoundTag> components,
                                  SubPredicates predicates) implements Predicate<ItemStack> {
    public static final Codec<ModernItemPredicate> CODEC = RecordCodecBuilder.create(i -> i.group(
        LoggedOptionalField.strict("items", IdSet.codec(Registries.ITEM)).forGetter(ModernItemPredicate::items),
        LoggedOptionalField.strict("count", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(ModernItemPredicate::count),
        LoggedOptionalField.strict("components", ItemComponentsNbt.CODEC).forGetter(ModernItemPredicate::components),
        LoggedOptionalField.strict("predicates", SubPredicates.CODEC, SubPredicates.EMPTY).forGetter(ModernItemPredicate::predicates)
    ).apply(i, ModernItemPredicate::new));

    @Override
    public boolean test(ItemStack stack) {
        if (items.isPresent() && !items.get().contains(stack.getItemHolder())) return false;
        if (!count.matches(stack.getCount())) return false;
        if (components.isPresent() && !components.get().isEmpty() && !NbtUtils.compareNbt(components.get(), stack.getTag(), true)) return false;
        return predicates.test(stack);
    }

    public record SubPredicates(Map<ResourceLocation, Dynamic<?>> raw, List<Predicate<ItemStack>> tests) implements Predicate<ItemStack> {
        public static final SubPredicates EMPTY = new SubPredicates(Map.of(), List.of());
        public static final Codec<SubPredicates> CODEC = Codec.unboundedMap(ResourceLocation.CODEC, Codec.PASSTHROUGH)
            .comapFlatMap(SubPredicates::compile, SubPredicates::raw);

        private static DataResult<SubPredicates> compile(Map<ResourceLocation, Dynamic<?>> raw) {
            List<Predicate<ItemStack>> tests = new ArrayList<>();
            for (Map.Entry<ResourceLocation, Dynamic<?>> entry : raw.entrySet()) {
                DataResult<Predicate<ItemStack>> test = compileOne(entry.getKey(), entry.getValue());
                if (test.error().isPresent()) {
                    String message = test.error().get().message();
                    return DataResult.error(() -> entry.getKey() + ": " + message);
                }
                tests.add(test.result().orElseThrow());
            }
            return DataResult.success(new SubPredicates(new LinkedHashMap<>(raw), List.copyOf(tests)));
        }

        private static DataResult<Predicate<ItemStack>> compileOne(ResourceLocation type, Dynamic<?> value) {
            if (!type.getNamespace().equals("minecraft")) return DataResult.error(() -> "Unknown item sub-predicate: " + type);
            return switch (type.getPath()) {
                case "damage" -> Damage.CODEC.parse(value).map(test -> test);
                case "enchantments" -> EnchantmentEntry.CODEC.listOf().parse(value).map(list -> stack -> matches(list, stack.getEnchantmentTags()));
                case "stored_enchantments" -> EnchantmentEntry.CODEC.listOf().parse(value).map(list -> stack -> matches(list, EnchantedBookItem.getEnchantments(stack)));
                case "potion_contents" -> BrewingCodecs.POTIONS.parse(value).map(potions -> stack -> matchesPotion(potions, stack));
                case "custom_data" -> CUSTOM_DATA.parse(value).map(tag -> stack -> NbtUtils.compareNbt(tag, stack.getTag(), true));
                default -> DataResult.error(() -> "Item sub-predicate " + type + " is not supported on Minecraft 1.20.1");
            };
        }

        @Override
        public boolean test(ItemStack stack) {
            for (int i = 0; i < tests.size(); i++) {
                if (!tests.get(i).test(stack)) return false;
            }
            return true;
        }
    }

    private static final Codec<CompoundTag> CUSTOM_DATA = Codec.either(Codec.STRING, CompoundTag.CODEC).comapFlatMap(either -> either.map(text -> {
        try {
            return DataResult.success(TagParser.parseTag(text));
        } catch (CommandSyntaxException e) {
            return DataResult.error(() -> "Not a valid NBT string: " + e.getMessage());
        }
    }, DataResult::success), Either::right);

    public record Damage(MinMaxBounds.Ints durability, MinMaxBounds.Ints damage) implements Predicate<ItemStack> {
        public static final Codec<Damage> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("durability", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(Damage::durability),
            LoggedOptionalField.strict("damage", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(Damage::damage)
        ).apply(i, Damage::new));

        @Override
        public boolean test(ItemStack stack) {
            if (!stack.isDamageableItem()) return false;
            int current = stack.getDamageValue();
            return durability.matches(stack.getMaxDamage() - current) && damage.matches(current);
        }
    }

    public record EnchantmentEntry(Optional<IdSet<Enchantment>> enchantments, MinMaxBounds.Ints levels) {
        public static final Codec<EnchantmentEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("enchantments", IdSet.codec(Registries.ENCHANTMENT)).forGetter(EnchantmentEntry::enchantments),
            LoggedOptionalField.strict("levels", BrewingCodecs.INTS, MinMaxBounds.Ints.ANY).forGetter(EnchantmentEntry::levels)
        ).apply(i, EnchantmentEntry::new));

        boolean containedIn(ListTag list) {
            if (enchantments.isPresent()) {
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag entry = list.getCompound(i);
                    ResourceLocation id = EnchantmentHelper.getEnchantmentId(entry);
                    if (id == null) continue;
                    Enchantment enchantment = BuiltInRegistries.ENCHANTMENT.get(id);
                    if (enchantment == null || !enchantments.get().contains(BuiltInRegistries.ENCHANTMENT.wrapAsHolder(enchantment))) continue;
                    int level = EnchantmentHelper.getEnchantmentLevel(entry);
                    if (level > 0 && (levels == MinMaxBounds.Ints.ANY || levels.matches(level))) return true;
                }
                return false;
            }
            if (levels != MinMaxBounds.Ints.ANY) {
                for (int i = 0; i < list.size(); i++) {
                    if (levels.matches(EnchantmentHelper.getEnchantmentLevel(list.getCompound(i)))) return true;
                }
                return false;
            }
            return !list.isEmpty();
        }
    }

    private static boolean matches(List<EnchantmentEntry> entries, ListTag list) {
        for (EnchantmentEntry entry : entries) {
            if (!entry.containedIn(list)) return false;
        }
        return true;
    }

    private static boolean matchesPotion(HolderSet<Potion> potions, ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(PotionUtils.TAG_POTION)) return false;
        Potion potion = PotionUtils.getPotion(stack);
        return potion != Potions.EMPTY && potions.contains(BuiltInRegistries.POTION.wrapAsHolder(potion));
    }

    static Codec<ModernItemPredicate> lazy() {
        return ExtraCodecs.lazyInitializedCodec(() -> CODEC);
    }
}
