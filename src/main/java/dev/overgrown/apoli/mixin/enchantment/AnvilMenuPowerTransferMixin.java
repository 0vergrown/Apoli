package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.overgrown.apoli.enchantment.AnvilPowerTransfer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuPowerTransferMixin {
    @Shadow private int repairItemCountCost;

    @ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/ListTag;isEmpty()Z"))
    private boolean apoli$powerBookCounts(boolean noEnchantments, @Local(ordinal = 2) ItemStack addition) {
        return noEnchantments && !AnvilPowerTransfer.isPowerBook(addition);
    }

    @Inject(method = "createResult", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/AnvilMenu;itemName:Ljava/lang/String;",
        opcode = Opcodes.GETFIELD, ordinal = 0))
    private void apoli$transferItemPowers(CallbackInfo ci, @Local(ordinal = 1) ItemStack result, @Local(ordinal = 2) ItemStack addition,
                                          @Local(ordinal = 0) LocalIntRef enchantCost) {
        if (repairItemCountCost != 0 || result.isEmpty() || addition.isEmpty()) return;
        int moved = AnvilPowerTransfer.transfer(addition, result);
        if (moved > 0) enchantCost.set(enchantCost.get() + moved);
    }
}
