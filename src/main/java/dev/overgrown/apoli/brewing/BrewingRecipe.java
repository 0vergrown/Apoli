package dev.overgrown.apoli.brewing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public class BrewingRecipe implements Recipe<Container> {
    public record Definition(PotionIngredient input, PotionIngredient reagent, ItemStackTemplate output) {
        public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
            PotionIngredient.CODEC.fieldOf("input").forGetter(Definition::input),
            PotionIngredient.CODEC.fieldOf("reagent").forGetter(Definition::reagent),
            ItemStackTemplate.CODEC.fieldOf("output").forGetter(Definition::output)
        ).apply(i, Definition::new));
    }

    private final ResourceLocation id;
    private final PotionIngredient input;
    private final PotionIngredient reagent;
    private final ItemStackTemplate output;

    public BrewingRecipe(ResourceLocation id, Definition definition) {
        this.id = id;
        this.input = definition.input();
        this.reagent = definition.reagent();
        this.output = definition.output();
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
    public boolean matches(Container container, Level level) {
        return container.getContainerSize() >= 2 && matches(container.getItem(0), container.getItem(1));
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return output.create();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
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
    public ResourceLocation getId() {
        return id;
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
