package dev.overgrown.apoli.condition.context;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class ItemCtx {

    private static final EquipmentSlot[] EQUIPMENT = EquipmentSlot.values();

    private final Level level;
    private final @Nullable LivingEntity holder;
    private final @Nullable Consumer<ItemStack> replacer;
    private ItemStack stack;

    public ItemCtx(ItemStack stack, Level level, @Nullable LivingEntity holder,
                   @Nullable Consumer<ItemStack> replacer) {
        this.stack = stack;
        this.level = level;
        this.holder = holder;
        this.replacer = replacer;
    }

    public ItemCtx(ItemStack stack, Level level, @Nullable LivingEntity holder) {
        this(stack, level, holder, null);
    }

    public static ItemCtx loose(ItemStack stack, Level level, @Nullable LivingEntity holder) {
        return new ItemCtx(stack, level, holder, replacement -> {});
    }

    public ItemStack stack() {
        return stack;
    }

    public Level level() {
        return level;
    }

    public @Nullable LivingEntity holder() {
        return holder;
    }

    public boolean replace(ItemStack replacement) {
        if (replacer != null) replacer.accept(replacement);
        else if (!swapHeld(holder, stack, replacement)) return false;
        stack = replacement;
        return true;
    }

    public static boolean swapHeld(@Nullable LivingEntity holder, ItemStack held, ItemStack replacement) {
        if (holder == null || held.isEmpty() || holder.getUseItem() == held) return false;
        if (holder instanceof Player player) {
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (inventory.getItem(i) != held) continue;
                inventory.setItem(i, replacement);
                return true;
            }
            if (player.containerMenu.getCarried() != held) return false;
            player.containerMenu.setCarried(replacement);
            return true;
        }
        for (EquipmentSlot slot : EQUIPMENT) {
            if (holder.getItemBySlot(slot) != held) continue;
            holder.setItemSlot(slot, replacement);
            return true;
        }
        return false;
    }
}
