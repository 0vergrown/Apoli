package dev.overgrown.apoli.mixin.flag;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.access.FinishingItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class ItemStackFinishMixin {

    @WrapOperation(method = "finishUsingItem", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/Item;finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack apoli$finishItem(Item item, ItemStack stack, Level level, LivingEntity user, Operation<ItemStack> original) {
        if (!(user instanceof FinishingItem finishing)) return original.call(item, stack, level, user);
        finishing.apoli$addFinishingItem(1);
        try {
            return original.call(item, stack, level, user);
        } finally {
            finishing.apoli$addFinishingItem(-1);
        }
    }
}
