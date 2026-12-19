package dev.overgrown.apoli.brewing;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

public final class ApoliBrewing {
    private ApoliBrewing() {}

    public static final ResourceLocation BREWING = ResourceLocation.withDefaultNamespace("brewing");
    public static final ResourceLocation BREWING_FUEL_ID = ResourceLocation.withDefaultNamespace("brewing_fuel");
    public static final TagKey<Item> BREWING_POTION_INPUTS = TagKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace("brewing_potion_inputs"));

    public static RecipeType<BrewingRecipe> TYPE;
    public static RecipeSerializer<BrewingRecipe> SERIALIZER;
    public static DataComponentType<BrewingFuel> BREWING_FUEL;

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

    public static void init() {
        register();
        if (BREWING_FUEL != null) {
            DefaultItemComponentEvents.MODIFY.register(context ->
                context.modify(Items.BLAZE_POWDER, builder -> builder.set(BREWING_FUEL, BrewingFuel.BLAZE_POWDER)));
        }
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> BrewingRecipes.onTagsChanged());
    }

    public static void register() {
        if (BuiltInRegistries.RECIPE_TYPE.containsKey(BREWING) || BuiltInRegistries.RECIPE_SERIALIZER.containsKey(BREWING)) {
            Apoli.LOGGER.error("[Apoli] Another mod already registered the minecraft:brewing recipe type, so Apoli's brewing recipes are turned off.");
        } else {
            TYPE = Registry.register(BuiltInRegistries.RECIPE_TYPE, BREWING, createType());
            SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, BREWING, new BrewingRecipeSerializer());
        }
        if (BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(BREWING_FUEL_ID)) {
            Apoli.LOGGER.error("[Apoli] Another mod already registered the minecraft:brewing_fuel component, so brewing stands only take blaze powder.");
        } else {
            BREWING_FUEL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, BREWING_FUEL_ID, createFuelComponent());
        }
    }
}
