package dev.overgrown.apoli.power.builtin;

import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.mixin.recipe.CraftingMenuAccessAccessor;
import dev.overgrown.apoli.power.ApoliIds;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.recipe.ApoliPowerRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

public final class ModifyCraftingHandler {

    private ModifyCraftingHandler() {}

    public interface QuickCraftMark {
        boolean apoli$consumeQuickCrafted(ItemStack stack);

        void apoli$markQuickCrafted(ItemStack stack);

        void apoli$swapTaken(ItemStack taken, ItemStack replacement);

        ItemStack apoli$consumeSwapped(ItemStack taken);
    }

    public static ItemStack modifyResult(Player player, Level level,
                                         @Nullable ResourceLocation recipeId, ItemStack original) {
        if (level.isClientSide() || original.isEmpty()) return original;
        ItemStack[] result = {original};
        PowerLookup.forEach(player, ApoliIds.MODIFY_CRAFTING, ModifyCraftingPower.Config.class, cfg -> {
            if (!applies(cfg, recipeId, result[0], level, player)) return;
            cfg.result().ifPresent(data -> result[0] = data.stack().copy());
            cfg.itemAction().ifPresent(a -> a.run(new ItemCtx(result[0], level, player, replaced -> result[0] = replaced)));
        });
        return result[0];
    }

    public static boolean quickCraft(Player player, AbstractContainerMenu menu, Slot slot, ItemStack result,
                                     Predicate<ItemStack> mover) {
        Level level = player.level();
        if (level.isClientSide() || result.isEmpty() || !PowerLookup.holdsType(player, ApoliIds.MODIFY_CRAFTING)) {
            return mover.test(result);
        }
        RecipeHolder<?> used = slot.container instanceof RecipeCraftingHolder holder ? holder.getRecipeUsed() : null;
        ResourceLocation recipeId = used == null ? null : used.id();
        boolean room = hasRoom(player, menu, result);
        boolean[] acted = {false};
        ItemStack[] crafted = {result};
        PowerLookup.forEach(player, ApoliIds.MODIFY_CRAFTING, ModifyCraftingPower.Config.class, cfg -> {
            if (cfg.itemActionAfterCrafting().isEmpty() || !applies(cfg, recipeId, crafted[0], level, player)) return;
            if (!acted[0]) {
                acted[0] = true;
                crafted[0] = result.copy();
            }
            if (!room) return;
            cfg.itemActionAfterCrafting().get().run(new ItemCtx(crafted[0], level, player, replaced -> crafted[0] = replaced));
        });
        if (!acted[0]) {
            boolean moved = mover.test(result);
            if (moved && slot instanceof QuickCraftMark mark) mark.apoli$markQuickCrafted(result);
            return moved;
        }
        if (!room) return false;
        while (!crafted[0].isEmpty()) {
            ItemStack part = crafted[0].split(crafted[0].getMaxStackSize());
            mover.test(part);
            if (!part.isEmpty()) player.drop(part, false);
        }
        result.setCount(0);
        return true;
    }

    private static boolean hasRoom(Player player, AbstractContainerMenu menu, ItemStack stack) {
        for (Slot slot : menu.slots) {
            if (slot.container != player.getInventory() || slot.getContainerSlot() >= Inventory.INVENTORY_SIZE) continue;
            ItemStack held = slot.getItem();
            if (held.isEmpty()) {
                if (slot.mayPlace(stack)) return true;
            } else if (stack.isStackable() && held.getCount() < slot.getMaxStackSize(held)
                && ItemStack.isSameItemSameComponents(held, stack)) {
                return true;
            }
        }
        return false;
    }

    public static void afterCraft(Player player, Slot slot, ItemStack taken, @Nullable ResourceLocation recipeId,
                                  boolean itemAction) {
        Level level = player.level();
        if (level.isClientSide() || !PowerLookup.holdsType(player, ApoliIds.MODIFY_CRAFTING)) return;
        ItemStack carried = player.containerMenu.getCarried();
        ItemStack merged = itemAction && mergedInto(carried, taken, player) ? taken.copy() : ItemStack.EMPTY;
        ItemStack[] crafted = {taken};
        BlockPos[] tablePos = {null};
        boolean[] resolvedPos = {false};
        PowerLookup.forEach(player, ApoliIds.MODIFY_CRAFTING, ModifyCraftingPower.Config.class, cfg -> {
            if (!applies(cfg, recipeId, crafted[0], level, player)) return;
            if (itemAction) cfg.itemActionAfterCrafting().ifPresent(a -> a.run(new ItemCtx(crafted[0], level, player, replaced -> {
                if (!ItemCtx.swapHeld(player, crafted[0], replaced) && slot instanceof QuickCraftMark mark) {
                    mark.apoli$swapTaken(taken, replaced);
                }
                crafted[0] = replaced;
            })));
            cfg.entityAction().ifPresent(a -> a.run(new EntityCtx(player, level)));
            if (cfg.blockAction().isPresent()) {
                if (!resolvedPos[0]) {
                    resolvedPos[0] = true;
                    tablePos[0] = craftingBlockPos(player);
                }
                if (tablePos[0] != null) {
                    cfg.blockAction().get().run(new BlockCtx(tablePos[0], level.getBlockState(tablePos[0]), level, player));
                }
            }
        });
        if (merged.isEmpty() || ItemStack.matches(merged, crafted[0]) || player.containerMenu.getCarried() != carried) return;
        carried.shrink(merged.getCount());
        player.getInventory().placeItemBackInInventory(crafted[0]);
    }

    private static boolean mergedInto(ItemStack carried, ItemStack taken, Player player) {
        if (carried == taken || carried.isEmpty() || !ItemStack.isSameItemSameComponents(carried, taken)) return false;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) == taken) return false;
        }
        return true;
    }

    private static boolean applies(ModifyCraftingPower.Config cfg, @Nullable ResourceLocation recipeId,
                                   ItemStack stack, Level level, Player player) {
        if (cfg.recipe().isPresent() && !cfg.recipe().get().equals(ApoliPowerRecipes.declaredId(recipeId))) return false;
        return cfg.itemCondition().isEmpty() || cfg.itemCondition().get().test(new ItemCtx(stack, level, player));
    }

    private static @Nullable BlockPos craftingBlockPos(Player player) {
        if (!(player.containerMenu instanceof CraftingMenu menu)) return null;
        return ((CraftingMenuAccessAccessor) menu).apoli$access()
            .evaluate((level, pos) -> pos)
            .orElse(null);
    }
}
