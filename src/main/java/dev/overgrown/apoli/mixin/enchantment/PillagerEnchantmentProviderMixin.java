package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(Pillager.class)
public abstract class PillagerEnchantmentProviderMixin extends AbstractIllager {
    private PillagerEnchantmentProviderMixin(EntityType<? extends AbstractIllager> type, Level level) {
        super(type, level);
    }

    @WrapOperation(method = "enchantSpawnedWeapon", at = @At(value = "INVOKE", target = "Ljava/util/Map;putIfAbsent(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object apoli$spawnCrossbow(Map<Enchantment, Integer> enchantments, Object enchantment, Object level, Operation<Object> original,
                                       @Local ItemStack crossbow, @Local(argsOnly = true) RandomSource random, @Local(argsOnly = true) float special) {
        if (!EnchantmentEngine.active()) return original.call(enchantments, enchantment, level);
        EnchantmentHooks.applyProvider(EnchantmentHooks.PILLAGER_SPAWN_CROSSBOW, crossbow, enchantments, random, special);
        return null;
    }

    @WrapOperation(method = "applyRaidBuffs", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;setEnchantments(Ljava/util/Map;Lnet/minecraft/world/item/ItemStack;)V"))
    private void apoli$raidCrossbow(Map<Enchantment, Integer> enchantments, ItemStack crossbow, Operation<Void> original,
                                    @Local Raid raid, @Local(argsOnly = true) int wave, @Share("apoli$keep") LocalBooleanRef keep) {
        if (!EnchantmentEngine.active()) {
            original.call(enchantments, crossbow);
            return;
        }
        ResourceLocation provider = wave > raid.getNumGroups(Difficulty.NORMAL) ? EnchantmentHooks.RAID_PILLAGER_POST_WAVE_5
            : wave > raid.getNumGroups(Difficulty.EASY) ? EnchantmentHooks.RAID_PILLAGER_POST_WAVE_3 : null;
        if (provider == null) {
            keep.set(true);
            return;
        }
        EnchantmentHooks.applyProvider(provider, crossbow, this.getRandom(), this.level().getCurrentDifficultyAt(this.blockPosition()).getSpecialMultiplier());
    }

    @WrapWithCondition(method = "applyRaidBuffs", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/monster/Pillager;setItemSlot(Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/item/ItemStack;)V"))
    private boolean apoli$keepSpawnCrossbow(Pillager pillager, EquipmentSlot slot, ItemStack stack, @Share("apoli$keep") LocalBooleanRef keep) {
        return !keep.get();
    }
}
