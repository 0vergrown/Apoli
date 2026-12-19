package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderMan.class)
public abstract class EnderManEnchantmentProviderMixin extends Monster {
    private EnderManEnchantmentProviderMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @WrapOperation(method = "dropCustomDeathLoot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;enchant(Lnet/minecraft/world/item/enchantment/Enchantment;I)V"))
    private void apoli$lootTool(ItemStack tool, Enchantment enchantment, int level, Operation<Void> original) {
        if (!EnchantmentEngine.active()) {
            original.call(tool, enchantment, level);
            return;
        }
        EnchantmentHooks.applyProvider(EnchantmentHooks.ENDERMAN_LOOT_DROP, tool, this.getRandom(),
            this.level().getCurrentDifficultyAt(this.blockPosition()).getSpecialMultiplier());
    }
}
