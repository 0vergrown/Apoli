package dev.overgrown.apoli.mixin.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.power.builtin.BlockPlaceHandler;
import dev.overgrown.apoli.power.builtin.PreventItemUseHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class BlockItemPlaceMixin {

    private static final String PLACE =
        "place(Lnet/minecraft/world/item/context/BlockPlaceContext;)Lnet/minecraft/world/InteractionResult;";
    private static final String USE_ON =
        "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;";
    private static final String ITEM_USE =
        "Lnet/minecraft/world/item/BlockItem;use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;";

    @Inject(method = PLACE, at = @At("HEAD"), cancellable = true)
    private void apoli$preventBlockPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Player player = context.getPlayer();
        if (player == null) return;
        if (BlockPlaceHandler.isPrevented(player, context.getLevel(), context.getHand(),
            context.getItemInHand(), context.getClickedPos(), apoli$onPos(context), context.getClickedFace())) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = PLACE, at = @At("RETURN"))
    private void apoli$actionOnBlockPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!cir.getReturnValue().consumesAction()) return;
        Player player = context.getPlayer();
        if (player == null) return;
        Level level = context.getLevel();
        InteractionHand hand = context.getHand();
        BlockPos toPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        ItemStack placed = context.getItemInHand();
        if (placed.isEmpty()) placed = new ItemStack(((BlockItem) (Object) this));
        BlockPlaceHandler.fireAfterPlace(player, level, hand, placed, toPos, apoli$onPos(context), face);
    }

    @WrapOperation(method = USE_ON, at = @At(value = "INVOKE", target = ITEM_USE))
    private InteractionResultHolder<ItemStack> apoli$preventEatingBlockItem(
            BlockItem item, Level level, Player player, InteractionHand hand,
            Operation<InteractionResultHolder<ItemStack>> original) {
        if (player != null) {
            ItemStack held = player.getItemInHand(hand);
            if (PreventItemUseHandler.isBlocked(player, hand, held, level)) {
                return InteractionResultHolder.fail(held);
            }
        }
        return original.call(item, level, player, hand);
    }

    private static BlockPos apoli$onPos(BlockPlaceContext context) {
        return ((UseOnContextAccessor) context).apoli$getHitResult().getBlockPos();
    }
}
