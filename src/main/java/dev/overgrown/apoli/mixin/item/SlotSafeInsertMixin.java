package dev.overgrown.apoli.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.power.builtin.DisableSlotPower;
import dev.overgrown.apoli.power.builtin.RestrictArmorPower;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Slot.class)
public abstract class SlotSafeInsertMixin {

    @WrapOperation(method = "safeInsert(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;mayPlace(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean apoli$refuseSealedSlot(Slot slot, ItemStack stack, Operation<Boolean> original) {
        return original.call(slot, stack) && !DisableSlotPower.refuses(slot, stack) && !RestrictArmorPower.refuses(slot, stack);
    }
}
