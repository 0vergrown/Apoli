package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.overgrown.apoli.enchantment.EnchantmentEffectComponents;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(TridentItem.class)
public abstract class TridentItemEnchantmentMixin {
    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getRiptide(Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$riptideRelease(ItemStack stack, Operation<Integer> original, @Local(argsOnly = true) LivingEntity user,
                                     @Share("apoli$strength") LocalFloatRef strength, @Share("apoli$java") LocalIntRef javaLevel) {
        int java = EnchantmentEngine.drives(Enchantments.RIPTIDE) ? 0 : original.call(stack);
        javaLevel.set(java);
        if (!EnchantmentEngine.active()) return java;
        float spin = EnchantmentEngine.getTridentSpinAttackStrength(stack, user);
        strength.set(spin);
        return java > 0 ? java : spin > 0.0F ? 1 : 0;
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;push(DDD)V"))
    private void apoli$riptideStrength(Player player, double x, double y, double z, Operation<Void> original,
                                       @Share("apoli$strength") LocalFloatRef strength, @Share("apoli$java") LocalIntRef javaLevel) {
        float spin = strength.get();
        if (spin <= 0.0F) {
            original.call(player, x, y, z);
            return;
        }
        int java = javaLevel.get();
        float vanilla = 3.0F * (1.0F + Math.max(java, 1)) / 4.0F;
        double scale = (java > 0 ? vanilla + spin : spin) / vanilla;
        original.call(player, x * scale, y * scale, z * scale);
    }

    @ModifyArg(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"), index = 2)
    private SoundEvent apoli$tridentSound(SoundEvent sound, @Local(argsOnly = true) ItemStack stack) {
        if (!EnchantmentEngine.active()) return sound;
        return EnchantmentEngine.pickHighestLevel(stack, EnchantmentEffectComponents.TRIDENT_SOUND).map(Holder::value).orElse(sound);
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getRiptide(Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$riptideUse(ItemStack stack, Operation<Integer> original, @Local(argsOnly = true) Player player) {
        int java = EnchantmentEngine.drives(Enchantments.RIPTIDE) ? 0 : original.call(stack);
        if (java > 0 || !EnchantmentEngine.active()) return java;
        return EnchantmentEngine.getTridentSpinAttackStrength(stack, player) > 0.0F ? 1 : 0;
    }
}
