package dev.overgrown.apoli.compat.appleskin;

import dev.overgrown.apoli.power.builtin.ModifyFoodHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import squeek.appleskin.api.food.FoodValues;

public final class AppleSkinFood {
    private AppleSkinFood() {}

    public static @Nullable FoodValues modify(Player player, ItemStack stack, @Nullable FoodValues current) {
        if (current == null) return null;
        ModifyFoodHandler.Values modified = ModifyFoodHandler.values(player, stack, current.hunger, current.saturationModifier);
        return modified == null ? current : new FoodValues(modified.nutrition(), modified.saturation());
    }
}
