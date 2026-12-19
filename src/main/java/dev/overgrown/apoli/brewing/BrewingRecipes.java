package dev.overgrown.apoli.brewing;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BrewingRecipes {
    private BrewingRecipes() {}

    private static final BrewingRecipe[] NONE = new BrewingRecipe[0];
    private static volatile Index index = new Index(NONE);

    public static void rebuild(RecipeManager manager) {
        if (ApoliBrewing.TYPE == null) return;
        rebuild(manager.getAllRecipesFor(ApoliBrewing.TYPE));
    }

    public static void rebuild(Collection<RecipeHolder<BrewingRecipe>> holders) {
        List<RecipeHolder<BrewingRecipe>> sorted = new ArrayList<>(holders);
        sorted.sort(Comparator.comparing(RecipeHolder::id));
        BrewingRecipe[] recipes = new BrewingRecipe[sorted.size()];
        for (int i = 0; i < recipes.length; i++) recipes[i] = sorted.get(i).value();
        index = new Index(recipes);
    }

    public static void onTagsChanged() {
        Index current = index;
        if (current.recipes.length > 0) index = new Index(current.recipes);
    }

    public static boolean isEmpty() {
        return index.recipes.length == 0;
    }

    public static boolean isReagent(ItemStack stack) {
        Index current = index;
        return current.recipes.length > 0 && !stack.isEmpty() && current.lookup().byReagent.containsKey(stack.getItem());
    }

    public static boolean isPotionInput(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(ApoliBrewing.BREWING_POTION_INPUTS)) return true;
        Index current = index;
        return current.recipes.length > 0 && current.lookup().inputs.contains(stack.getItem());
    }

    public static @Nullable BrewingRecipe find(ItemStack input, ItemStack reagent) {
        Index current = index;
        if (current.recipes.length == 0 || input.isEmpty() || reagent.isEmpty()) return null;
        BrewingRecipe[] candidates = current.lookup().byReagent.get(reagent.getItem());
        if (candidates == null) return null;
        for (BrewingRecipe recipe : candidates) {
            if (recipe.matches(input, reagent)) return recipe;
        }
        return null;
    }

    public static BrewingRecipe[] all() {
        return index.recipes.clone();
    }

    private static final class Index {
        final BrewingRecipe[] recipes;
        private volatile Lookup lookup;

        Index(BrewingRecipe[] recipes) {
            this.recipes = recipes;
        }

        Lookup lookup() {
            Lookup built = lookup;
            if (built == null) {
                built = Lookup.build(recipes);
                lookup = built;
            }
            return built;
        }
    }

    private record Lookup(Map<Item, BrewingRecipe[]> byReagent, Set<Item> inputs) {
        static Lookup build(BrewingRecipe[] recipes) {
            Map<Item, List<BrewingRecipe>> grouped = new Reference2ObjectOpenHashMap<>();
            Set<Item> inputs = new ReferenceOpenHashSet<>();
            for (BrewingRecipe recipe : recipes) {
                for (ItemStack stack : recipe.reagent().ingredient().getItems()) {
                    if (stack.isEmpty()) continue;
                    List<BrewingRecipe> list = grouped.computeIfAbsent(stack.getItem(), item -> new ArrayList<>(2));
                    if (!list.contains(recipe)) list.add(recipe);
                }
                for (ItemStack stack : recipe.input().ingredient().getItems()) {
                    if (!stack.isEmpty()) inputs.add(stack.getItem());
                }
            }
            Map<Item, BrewingRecipe[]> byReagent = new Reference2ObjectOpenHashMap<>(grouped.size());
            for (Map.Entry<Item, List<BrewingRecipe>> entry : grouped.entrySet()) {
                byReagent.put(entry.getKey(), entry.getValue().toArray(NONE));
            }
            return new Lookup(byReagent, inputs);
        }
    }
}
