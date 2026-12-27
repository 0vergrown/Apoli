package dev.overgrown.apoli.compat.forge.mixin.client;

import dev.overgrown.apoli.compat.appleskin.AppleSkinFood;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import squeek.appleskin.api.event.FoodValuesEvent;
import squeek.appleskin.api.food.FoodValues;

@Mixin(value = FoodValuesEvent.class, remap = false)
@Environment(EnvType.CLIENT)
public abstract class AppleSkinFoodValuesMixin {
    @Shadow public FoodValues modifiedFoodValues;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void apoli$applyFoodPowers(Player player, ItemStack stack, FoodValues defaults, FoodValues modified,
                                       CallbackInfo ci) {
        modifiedFoodValues = AppleSkinFood.modify(player, stack, modified);
    }
}
