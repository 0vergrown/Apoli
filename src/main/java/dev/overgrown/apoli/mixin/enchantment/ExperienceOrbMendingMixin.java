package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.overgrown.apoli.enchantment.EnchantmentEffectComponents;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.Predicate;

@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMendingMixin {
    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getRandomItemWith(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Predicate;)Ljava/util/Map$Entry;"))
    private Map.Entry<EquipmentSlot, ItemStack> apoli$repairWithXp(Enchantment enchantment, LivingEntity living, Predicate<ItemStack> filter,
                                                                  Operation<Map.Entry<EquipmentSlot, ItemStack>> original) {
        if (!EnchantmentEngine.drives(enchantment)) return original.call(enchantment, living, filter);
        return EnchantmentEngine.getRandomItemWith(EnchantmentEffectComponents.REPAIR_WITH_XP, living, filter)
            .filter(item -> item.inSlot() != null)
            .map(item -> Map.entry(item.inSlot(), item.itemStack()))
            .orElse(null);
    }

    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;xpToDurability(I)I"))
    private int apoli$repairAmount(ExperienceOrb orb, int value, Operation<Integer> original, @Local(argsOnly = true) Player player,
                                   @Local(argsOnly = true) int experience, @Local ItemStack stack, @Share("apoli$repair") LocalIntRef repair) {
        if (!EnchantmentEngine.drives(Enchantments.MENDING) || !(player.level() instanceof ServerLevel serverLevel)) return original.call(orb, value);
        int amount = EnchantmentEngine.modifyDurabilityToRepairFromXp(serverLevel, stack, experience);
        repair.set(amount == 0 ? -1 : amount);
        return amount;
    }

    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;durabilityToXp(I)I"))
    private int apoli$experienceUsed(ExperienceOrb orb, int repaired, Operation<Integer> original, @Local(argsOnly = true) int experience,
                                     @Share("apoli$repair") LocalIntRef repair) {
        int amount = repair.get();
        if (amount == 0) return original.call(orb, repaired);
        if (amount < 0) return experience;
        return repaired * experience / amount;
    }
}
