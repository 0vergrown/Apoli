package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(Vindicator.class)
public abstract class VindicatorEnchantmentProviderMixin extends AbstractIllager {
    private VindicatorEnchantmentProviderMixin(EntityType<? extends AbstractIllager> type, Level level) {
        super(type, level);
    }

    @WrapOperation(method = "applyRaidBuffs", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;setEnchantments(Ljava/util/Map;Lnet/minecraft/world/item/ItemStack;)V"))
    private void apoli$raidAxe(Map<Enchantment, Integer> enchantments, ItemStack axe, Operation<Void> original, @Local Raid raid, @Local(argsOnly = true) int wave) {
        if (!EnchantmentEngine.active()) {
            original.call(enchantments, axe);
            return;
        }
        EnchantmentHooks.applyProvider(wave > raid.getNumGroups(Difficulty.NORMAL) ? EnchantmentHooks.RAID_VINDICATOR_POST_WAVE_5 : EnchantmentHooks.RAID_VINDICATOR,
            axe, this.random, this.level().getCurrentDifficultyAt(this.blockPosition()).getSpecialMultiplier());
    }
}
