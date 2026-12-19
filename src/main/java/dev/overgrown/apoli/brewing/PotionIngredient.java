package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.Optional;
import java.util.function.Predicate;

public record PotionIngredient(Ingredient ingredient, Optional<PotionsPredicate> potions) implements Predicate<ItemStack> {
    private static final Codec<Ingredient> ITEM_SET_INGREDIENT = RegistryCodecs.homogeneousList(Registries.ITEM)
        .flatXmap(PotionIngredient::fromItems, ingredient -> DataResult.error(() -> "This ingredient is written in the object form"));

    public static final Codec<Ingredient> INGREDIENT_CODEC = Codec.withAlternative(Ingredient.CODEC_NONEMPTY, ITEM_SET_INGREDIENT);

    public static final MapCodec<PotionIngredient> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        INGREDIENT_CODEC.fieldOf("item").forGetter(PotionIngredient::ingredient),
        PotionsPredicate.CODEC.optionalFieldOf("potion_contents").forGetter(PotionIngredient::potions)
    ).apply(i, PotionIngredient::new));

    @Override
    public boolean test(ItemStack stack) {
        return ingredient.test(stack) && (potions.isEmpty() || potions.get().matches(stack));
    }

    private static DataResult<Ingredient> fromItems(HolderSet<Item> items) {
        Optional<TagKey<Item>> tag = items.unwrapKey();
        if (tag.isPresent()) return DataResult.success(Ingredient.of(tag.get()));
        if (items.size() == 0) return DataResult.error(() -> "Item list cannot be empty");
        ItemLike[] list = new ItemLike[items.size()];
        for (int i = 0; i < list.length; i++) list[i] = items.get(i).value();
        return DataResult.success(Ingredient.of(list));
    }
}
