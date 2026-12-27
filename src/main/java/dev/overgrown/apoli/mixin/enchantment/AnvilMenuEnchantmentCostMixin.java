package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.overgrown.apoli.enchantment.EnchantmentData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuEnchantmentCostMixin extends ItemCombinerMenu {
    private AnvilMenuEnchantmentCostMixin(@Nullable MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @Unique
    private static int apoli$rarityCost(Enchantment.Rarity rarity) {
        return switch (rarity) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 4;
            case VERY_RARE -> 8;
        };
    }

    @Unique
    private boolean apoli$bookSacrifice() {
        ItemStack sacrifice = this.inputSlots.getItem(1);
        return sacrifice.is(Items.ENCHANTED_BOOK) && !EnchantedBookItem.getEnchantments(sacrifice).isEmpty();
    }

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/Enchantment;getRarity()Lnet/minecraft/world/item/enchantment/Enchantment$Rarity;"))
    private Enchantment.Rarity apoli$anvilCost(Enchantment enchantment, Operation<Enchantment.Rarity> original, @Local(ordinal = 0) int total,
                                               @Share("apoli$anvilCost") LocalIntRef anvilCost, @Share("apoli$rarityCost") LocalIntRef rarityCost,
                                               @Share("apoli$costBefore") LocalIntRef costBefore) {
        Enchantment.Rarity rarity = original.call(enchantment);
        EnchantmentData data = EnchantmentData.of(enchantment);
        anvilCost.set(data == null ? -1 : data.definition().anvilCost());
        rarityCost.set(apoli$rarityCost(rarity));
        costBefore.set(total);
        return rarity;
    }

    @ModifyVariable(method = "createResult", ordinal = 0, at = @At(value = "STORE", ordinal = 0), slice = @Slice(from = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/Enchantment;getRarity()Lnet/minecraft/world/item/enchantment/Enchantment$Rarity;")))
    private int apoli$enchantmentCost(int total, @Share("apoli$anvilCost") LocalIntRef anvilCost, @Share("apoli$rarityCost") LocalIntRef rarityCost,
                                      @Share("apoli$costBefore") LocalIntRef costBefore) {
        int cost = anvilCost.get();
        if (cost < 0) return total;
        anvilCost.set(-1);
        boolean book = this.apoli$bookSacrifice();
        int produced = book ? Math.max(1, rarityCost.get() / 2) : rarityCost.get();
        int desired = book ? Math.max(1, cost / 2) : cost;
        int before = costBefore.get();
        return produced <= 0 ? total : before + desired * ((total - before) / produced);
    }
}
