package dev.overgrown.apoli.compat.backpack.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.overgrown.apoli.compat.backpack.BackpackMenus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StorageContainerMenuBase.StorageUpgradeSlot.class)
public abstract class StorageUpgradeSlotMixin {

    @Shadow
    @Final
    StorageContainerMenuBase<?> this$0;

    @Shadow
    @Final
    private int slotIndex;

    @ModifyReturnValue(method = "mayPlace(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private boolean apoli$mayInstall(boolean original, ItemStack stack) {
        return original
            && BackpackMenus.mayInstall(this$0, ((StorageMenuAccessor) this$0).apoli$player(), slotIndex, stack);
    }

    @ModifyReturnValue(method = "mayPickup(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("RETURN"))
    private boolean apoli$mayTakeOut(boolean original, Player player) {
        return original && BackpackMenus.mayTakeOut(this$0, slotIndex);
    }
}
