package dev.overgrown.apoli.brewing;

import dev.overgrown.apoli.Apoli;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class ApoliBrewing {
    private ApoliBrewing() {}

    public static final ResourceLocation BREWING = ResourceLocation.withDefaultNamespace("brewing");
    public static final ResourceLocation BREWING_FUEL_ID = ResourceLocation.withDefaultNamespace("brewing_fuel");
    public static final TagKey<Item> BREWING_POTION_INPUTS = TagKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace("brewing_potion_inputs"));

    public static RecipeType<BrewingRecipe> TYPE;
    public static RecipeSerializer<BrewingRecipe> SERIALIZER;
    public static DataComponentType<BrewingFuel> BREWING_FUEL;

    private static boolean recipeConflict;

    public static RecipeType<BrewingRecipe> createType() {
        return new RecipeType<>() {
            @Override
            public String toString() {
                return BREWING.getPath();
            }
        };
    }

    public static DataComponentType<BrewingFuel> createFuelComponent() {
        return DataComponentType.<BrewingFuel>builder()
            .persistent(BrewingFuel.CODEC)
            .networkSynchronized(BrewingFuel.STREAM_CODEC)
            .build();
    }

    public static void register(RegisterEvent event) {
        event.register(Registries.RECIPE_TYPE, helper -> {
            if (BuiltInRegistries.RECIPE_TYPE.containsKey(BREWING)) {
                recipeConflict = true;
                Apoli.LOGGER.error("[Apoli] Another mod already registered the minecraft:brewing recipe type, so Apoli's brewing recipes are turned off.");
                return;
            }
            TYPE = createType();
            helper.register(BREWING, TYPE);
        });
        event.register(Registries.RECIPE_SERIALIZER, helper -> {
            if (recipeConflict || BuiltInRegistries.RECIPE_SERIALIZER.containsKey(BREWING)) {
                if (!recipeConflict) {
                    Apoli.LOGGER.error("[Apoli] Another mod already registered the minecraft:brewing recipe serializer, so Apoli's brewing recipes are turned off.");
                }
                recipeConflict = true;
                TYPE = null;
                return;
            }
            SERIALIZER = new BrewingRecipeSerializer();
            helper.register(BREWING, SERIALIZER);
        });
        event.register(Registries.DATA_COMPONENT_TYPE, helper -> {
            if (BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(BREWING_FUEL_ID)) {
                Apoli.LOGGER.error("[Apoli] Another mod already registered the minecraft:brewing_fuel component, so brewing stands only take blaze powder.");
                return;
            }
            BREWING_FUEL = createFuelComponent();
            helper.register(BREWING_FUEL_ID, BREWING_FUEL);
        });
    }

    public static void modifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        if (BREWING_FUEL != null) {
            event.modify(Items.BLAZE_POWDER, builder -> builder.set(BREWING_FUEL, BrewingFuel.BLAZE_POWDER));
        }
    }

    public static void onTagsUpdated(TagsUpdatedEvent event) {
        BrewingRecipes.onTagsChanged();
    }
}
