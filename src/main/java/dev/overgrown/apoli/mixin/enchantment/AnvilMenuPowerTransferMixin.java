package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.overgrown.apoli.enchantment.AnvilPowerTransfer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuPowerTransferMixin {
    @Shadow private int repairItemCountCost;

    @ModifyArg(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(JJJ)J"), index = 0)
    private long apoli$transferItemPowers(long cost, @Local(ordinal = 1) ItemStack result, @Local(ordinal = 2) ItemStack addition,
                                          @Local(ordinal = 0) LocalIntRef enchantCost) {
        if (repairItemCountCost != 0 || result.isEmpty() || addition.isEmpty()) return cost;
        int moved = AnvilPowerTransfer.transfer(addition, result);
        if (moved <= 0) return cost;
        enchantCost.set(enchantCost.get() + moved);
        return cost + moved;
    }
}
