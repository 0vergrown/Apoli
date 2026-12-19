package dev.overgrown.apoli.brewing;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

public final class BrewingFuels {
    private BrewingFuels() {}

    public static @Nullable BrewingFuel of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (ApoliBrewing.BREWING_FUEL != null) return stack.get(ApoliBrewing.BREWING_FUEL);
        return stack.is(Items.BLAZE_POWDER) ? BrewingFuel.BLAZE_POWDER : null;
    }

    public static boolean isFuel(ItemStack stack) {
        return of(stack) != null;
    }

    public static boolean acceptsFuel(ItemStack stack, boolean vanillaResult) {
        return isFuel(stack) || vanillaResult && !stack.is(Items.BLAZE_POWDER);
    }
}
