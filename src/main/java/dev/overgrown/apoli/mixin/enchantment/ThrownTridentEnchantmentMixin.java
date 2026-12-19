package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownTrident.class)
public abstract class ThrownTridentEnchantmentMixin extends AbstractArrow {
    @Shadow
    private ItemStack tridentItem;

    private ThrownTridentEnchantmentMixin(EntityType<? extends AbstractArrow> type, Level level) {
        super(type, level);
    }

    @WrapOperation(method = {"<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V", "readAdditionalSaveData"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getLoyalty(Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$returnAcceleration(ItemStack stack, Operation<Integer> original) {
        int java = EnchantmentEngine.drives(Enchantments.LOYALTY) ? 0 : original.call(stack);
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return java;
        return Mth.clamp(java + EnchantmentEngine.getTridentReturnToOwnerAcceleration(serverLevel, stack, this), 0, 127);
    }

    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean apoli$enchantedHit(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return original.call(target, source, amount);
        boolean hurt = original.call(target, source, EnchantmentEngine.modifyDamage(serverLevel, this.tridentItem, target, source, amount));
        if (hurt && target.getType() != EntityType.ENDERMAN) {
            EnchantmentEngine.doPostAttackEffectsWithItemSource(serverLevel, target, source, this.tridentItem);
        }
        return hurt;
    }

    @WrapOperation(method = "isChanneling", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;hasChanneling(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean apoli$javaChanneling(ItemStack stack, Operation<Boolean> original) {
        return !EnchantmentEngine.drives(Enchantments.CHANNELING) && original.call(stack);
    }
}
