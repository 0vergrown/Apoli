package dev.overgrown.apoli.mixin.recipe;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.power.builtin.ModifyCraftingHandler;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Slot.class)
public abstract class SlotSafeTakeMixin {

    @ModifyReturnValue(method = "safeTake", at = @At("RETURN"))
    private ItemStack apoli$takeSwapped(ItemStack taken) {
        return (Object) this instanceof ModifyCraftingHandler.QuickCraftMark mark ? mark.apoli$consumeSwapped(taken) : taken;
    }
}
