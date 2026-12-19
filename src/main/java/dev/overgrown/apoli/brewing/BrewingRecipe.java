package dev.overgrown.apoli.brewing;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public class BrewingRecipe implements Recipe<BrewingInput> {
    public static final MapCodec<BrewingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        PotionIngredient.MAP_CODEC.codec().fieldOf("input").forGetter(BrewingRecipe::input),
        PotionIngredient.MAP_CODEC.codec().fieldOf("reagent").forGetter(BrewingRecipe::reagent),
        ItemStackTemplate.CODEC.fieldOf("output").forGetter(BrewingRecipe::output)
    ).apply(i, BrewingRecipe::new));

    private final PotionIngredient input;
    private final PotionIngredient reagent;
    private final ItemStackTemplate output;

    public BrewingRecipe(PotionIngredient input, PotionIngredient reagent, ItemStackTemplate output) {
        this.input = input;
        this.reagent = reagent;
        this.output = output;
    }

    public PotionIngredient input() {
        return input;
    }

    public PotionIngredient reagent() {
        return reagent;
    }

    public ItemStackTemplate output() {
        return output;
    }

    public boolean matches(ItemStack input, ItemStack reagent) {
        return this.input.test(input) && this.reagent.test(reagent);
    }

    @Override
    public boolean matches(BrewingInput brewingInput, Level level) {
        return matches(brewingInput.input(), brewingInput.reagent());
    }

    @Override
    public ItemStack assemble(BrewingInput brewingInput, HolderLookup.Provider provider) {
        return output.create();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider provider) {
        return output.create(false);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, input.ingredient(), reagent.ingredient());
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(Items.BREWING_STAND);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ApoliBrewing.SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return ApoliBrewing.TYPE;
    }
}
