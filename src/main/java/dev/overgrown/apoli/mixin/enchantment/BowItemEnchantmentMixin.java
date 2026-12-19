package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(BowItem.class)
public abstract class BowItemEnchantmentMixin {
    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$javaBowLevel(Enchantment enchantment, ItemStack stack, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, stack);
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ArrowItem;createArrow(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/projectile/AbstractArrow;"))
    private AbstractArrow apoli$spawnArrow(ArrowItem item, Level level, ItemStack ammo, LivingEntity shooter, Operation<AbstractArrow> original,
                                           @Local(argsOnly = true) ItemStack bow, @Share("apoli$engine") LocalBooleanRef engine,
                                           @Share("apoli$ammo") LocalIntRef ammoUse, @Share("apoli$cancel") LocalBooleanRef cancel) {
        AbstractArrow arrow = original.call(item, level, ammo, shooter);
        if (!EnchantmentEngine.active() || !(level instanceof ServerLevel serverLevel)) return arrow;
        engine.set(true);
        boolean infinite = shooter instanceof Player player && player.getAbilities().instabuild;
        int use = infinite ? 0 : EnchantmentEngine.processAmmoUse(serverLevel, bow, ammo, 1);
        ammoUse.set(use);
        if (use > ammo.getCount()) {
            cancel.set(true);
            return arrow;
        }
        if (use == 0) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        EnchantmentHooks.arrowSpawned(serverLevel, arrow, bow, ammo);
        return arrow;
    }

    @WrapWithCondition(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private boolean apoli$skipEmptyShot(ItemStack bow, int amount, LivingEntity shooter, Consumer<?> onBreak, @Share("apoli$cancel") LocalBooleanRef cancel) {
        return !cancel.get();
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean apoli$projectileCount(Level level, Entity entity, Operation<Boolean> original, @Local(argsOnly = true) ItemStack bow,
                                          @Local(argsOnly = true) LivingEntity shooter, @Local(ordinal = 1) ItemStack ammo, @Local(ordinal = 0) float power,
                                          @Share("apoli$engine") LocalBooleanRef engine, @Share("apoli$cancel") LocalBooleanRef cancel) {
        if (cancel.get()) return false;
        if (!engine.get() || !(level instanceof ServerLevel serverLevel) || !(entity instanceof AbstractArrow main)) return original.call(level, entity);
        int count = EnchantmentEngine.processProjectileCount(serverLevel, bow, shooter, 1);
        if (count <= 1) return original.call(level, entity);
        float spread = EnchantmentEngine.processProjectileSpread(serverLevel, bow, shooter, 0.0F);
        float step = 2.0F * spread / (count - 1);
        float offset = (count - 1) % 2 * step / 2.0F;
        float sign = 1.0F;
        ArrowItem arrowItem = ammo.getItem() instanceof ArrowItem held ? held : (ArrowItem) Items.ARROW;
        boolean spawned = false;
        for (int index = 0; index < count; index++) {
            float angle = offset + sign * ((index + 1) / 2) * step;
            sign = -sign;
            if (index == 0) {
                if (angle != 0.0F) main.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0F, power * 3.0F, 1.0F);
                spawned |= original.call(level, main);
            } else {
                ItemStack copy = ammo.copyWithCount(1);
                AbstractArrow extra = arrowItem.createArrow(level, copy, shooter);
                extra.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                extra.setBaseDamage(main.getBaseDamage());
                extra.setKnockback(main.getKnockback());
                extra.setCritArrow(main.isCritArrow());
                if (main.getRemainingFireTicks() > 0) extra.setRemainingFireTicks(main.getRemainingFireTicks());
                EnchantmentHooks.arrowSpawned(serverLevel, extra, bow, copy);
                extra.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0F, power * 3.0F, 1.0F);
                spawned |= level.addFreshEntity(extra);
                bow.hurtAndBreak(1, shooter, broken -> broken.broadcastBreakEvent(broken.getUsedItemHand()));
            }
            if (bow.isEmpty()) break;
        }
        return spawned;
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void apoli$ammoUse(ItemStack ammo, int amount, Operation<Void> original, @Local(argsOnly = true) Level level,
                               @Share("apoli$engine") LocalBooleanRef engine, @Share("apoli$ammo") LocalIntRef ammoUse, @Share("apoli$cancel") LocalBooleanRef cancel) {
        if (level.isClientSide) {
            if (!EnchantmentEngine.active()) original.call(ammo, amount);
            return;
        }
        if (!engine.get()) {
            original.call(ammo, amount);
            return;
        }
        if (!cancel.get() && ammoUse.get() > 0) original.call(ammo, ammoUse.get());
    }
}
