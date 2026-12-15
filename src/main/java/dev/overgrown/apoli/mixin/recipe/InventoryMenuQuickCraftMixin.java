package dev.overgrown.apoli.mixin.recipe;

import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.ModifyCraftingHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(InventoryMenu.class)
public abstract class InventoryMenuQuickCraftMixin {

    @ModifyArg(
        method = "quickMoveStack",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/InventoryMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z", ordinal = 0),
        index = 0
    )
    private ItemStack apoli$quickCraft(ItemStack result, @Local(argsOnly = true) Player player, @Local(argsOnly = true) int index) {
        if (index == 0) ModifyCraftingHandler.quickCraft(player, ((AbstractContainerMenu) (Object) this).getSlot(0), result);
        return result;
    }
}
