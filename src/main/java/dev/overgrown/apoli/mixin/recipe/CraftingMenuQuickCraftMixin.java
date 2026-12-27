package dev.overgrown.apoli.mixin.recipe;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.ModifyCraftingHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftingMenu.class)
public abstract class CraftingMenuQuickCraftMixin {

    @WrapOperation(
        method = "quickMoveStack",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/CraftingMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z", ordinal = 0)
    )
    private boolean apoli$quickCraft(CraftingMenu menu, ItemStack result, int from, int to, boolean backwards, Operation<Boolean> move,
                                     @Local(argsOnly = true) Player player, @Local(argsOnly = true) int index) {
        if (index != 0) return move.call(menu, result, from, to, backwards);
        return ModifyCraftingHandler.quickCraft(player, menu, menu.getSlot(0), result,
            stack -> move.call(menu, stack, from, to, backwards));
    }
}
