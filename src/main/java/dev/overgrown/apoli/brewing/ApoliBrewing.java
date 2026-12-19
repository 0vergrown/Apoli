package dev.overgrown.apoli.brewing;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

public final class ApoliBrewing {
    private ApoliBrewing() {}

    public static final ResourceLocation BREWING = new ResourceLocation("brewing");
    public static final TagKey<Item> BREWING_POTION_INPUTS = TagKey.create(Registries.ITEM, new ResourceLocation("brewing_potion_inputs"));

    public static RecipeType<BrewingRecipe> TYPE;
    public static RecipeSerializer<BrewingRecipe> SERIALIZER;

    public static RecipeType<BrewingRecipe> createType() {
        return new RecipeType<>() {
            @Override
            public String toString() {
                return BREWING.getPath();
            }
        };
    }

    public static void init() {
        register();
        CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> BrewingRecipes.onTagsChanged());
    }

    public static void register() {
        if (BuiltInRegistries.RECIPE_TYPE.containsKey(BREWING) || BuiltInRegistries.RECIPE_SERIALIZER.containsKey(BREWING)) {
            Apoli.LOGGER.error("[Apoli] Another mod already registered the minecraft:brewing recipe type, so Apoli's brewing recipes are turned off.");
            return;
        }
        TYPE = Registry.register(BuiltInRegistries.RECIPE_TYPE, BREWING, createType());
        SERIALIZER = Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, BREWING, new BrewingRecipeSerializer());
    }
}
