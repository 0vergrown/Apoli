package dev.overgrown.apoli.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.DisableSlotPower;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuDisableSlotMixin {

    private static final String DO_CLICK =
        "doClick(IILnet/minecraft/world/inventory/ClickType;Lnet/minecraft/world/entity/player/Player;)V";
    private static final String MOVE_ITEM_STACK_TO =
        "moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z";

    @WrapOperation(method = {DO_CLICK, MOVE_ITEM_STACK_TO}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/inventory/Slot;mayPlace(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean apoli$refuseDisabledSlot(Slot slot, ItemStack stack, Operation<Boolean> original) {
        return original.call(slot, stack) && !DisableSlotPower.refuses(slot, stack);
    }

    @WrapOperation(method = DO_CLICK, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/inventory/Slot;mayPickup(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean apoli$refuseSwapIntoDisabledSlot(Slot slot, Player player, Operation<Boolean> original,
                                                     @Local(argsOnly = true) ClickType clickType,
                                                     @Local(argsOnly = true, ordinal = 1) int button) {
        if (!original.call(slot, player)) return false;
        if (clickType != ClickType.SWAP || !DisableSlotPower.has(player)) return true;
        ItemStack moving = slot.getItem();
        return moving.isEmpty() || !DisableSlotPower.disabled(player, button, moving);
    }
}
