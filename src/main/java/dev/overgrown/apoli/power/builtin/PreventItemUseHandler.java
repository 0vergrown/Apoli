package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class PreventItemUseHandler {
    private PreventItemUseHandler() {}

    public static boolean isBlocked(Player user, InteractionHand hand, ItemStack stack, Level level) {
        if (stack.isEmpty()) return false;
        ItemCtx ctx = new ItemCtx(stack, level, user);
        boolean[] block = new boolean[]{false};
        PowerLookup.forEach(user, ApoliIds.PREVENT_ITEM_USE, PreventItemUsePower.Config.class, cfg -> {
            if (block[0] || !BlockInteractionHelper.handMatches(cfg.hands(), hand)) return;
            if (cfg.itemCondition().isEmpty() || cfg.itemCondition().get().test(ctx)) {
                block[0] = true;
            }
        });
        return block[0];
    }

    public static boolean blocksFinishing(Player user, ItemStack stack, Level level) {
        return isBlocked(user, handOf(user, stack), stack, level);
    }

    private static InteractionHand handOf(Player user, ItemStack stack) {
        if (user.isUsingItem()) return user.getUsedItemHand();
        return user.getOffhandItem() == stack ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }
}
