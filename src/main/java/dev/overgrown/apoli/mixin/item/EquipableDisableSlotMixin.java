package dev.overgrown.apoli.mixin.item;

import dev.overgrown.apoli.power.builtin.DisableSlotPower;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Equipable.class)
public interface EquipableDisableSlotMixin {
    @Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
    private void apoli$refuseDisabledEquip(Item item, Level level, Player player, InteractionHand hand,
                                           CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (!DisableSlotPower.has(player)) return;
        ItemStack stack = player.getItemInHand(hand);
        int index = DisableSlotPower.containerIndexOf(((Equipable) (Object) this).getEquipmentSlot());
        if (index >= 0 && DisableSlotPower.disabled(player, index, stack)) {
            cir.setReturnValue(InteractionResultHolder.fail(stack));
        }
    }
}
