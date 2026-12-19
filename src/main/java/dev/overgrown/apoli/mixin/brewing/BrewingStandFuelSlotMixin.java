package dev.overgrown.apoli.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.brewing.BrewingFuels;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$FuelSlot")
public abstract class BrewingStandFuelSlotMixin {
    @ModifyReturnValue(method = "mayPlaceItem", at = @At("RETURN"))
    private static boolean apoli$brewingFuel(boolean original, @Local(argsOnly = true) ItemStack stack) {
        return BrewingFuels.acceptsFuel(stack, original);
    }
}
