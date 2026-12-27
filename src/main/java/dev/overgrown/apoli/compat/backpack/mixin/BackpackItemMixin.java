package dev.overgrown.apoli.compat.backpack.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.power.builtin.PreventBackpackPower;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BackpackItem.class)
public abstract class BackpackItemMixin {

    @ModifyExpressionValue(method = {
        "overrideStackedOnOther(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/inventory/Slot;Lnet/minecraft/world/inventory/ClickAction;Lnet/minecraft/world/entity/player/Player;)Z",
        "overrideOtherStackedOnMe(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/inventory/Slot;Lnet/minecraft/world/inventory/ClickAction;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/SlotAccess;)Z"
    }, at = @At(value = "INVOKE",
        target = "Lnet/p3pp3rf1y/sophisticatedbackpacks/backpack/BackpackItem;hasCreativeScreenContainerOpen(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean apoli$preventStashing(boolean original, @Local(argsOnly = true, ordinal = 0) ItemStack backpack,
                                          @Local(argsOnly = true) Player player) {
        return original || PreventBackpackPower.stops(player, backpack, null);
    }
}
