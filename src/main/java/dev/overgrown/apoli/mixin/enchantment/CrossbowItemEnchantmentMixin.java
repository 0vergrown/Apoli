package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.overgrown.apoli.enchantment.EnchantmentEffectComponents;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

@Mixin(CrossbowItem.class)
public abstract class CrossbowItemEnchantmentMixin {
    @Unique
    private static final RandomSource APOLI$CHARGE_RANDOM = RandomSource.createThreadSafe();

    @WrapOperation(method = {"tryLoadProjectiles", "getArrow", "getChargeDuration"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private static int apoli$javaCrossbowLevel(Enchantment enchantment, ItemStack stack, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, stack);
    }

    @WrapOperation(method = "onUseTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getItemEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/item/ItemStack;)I"))
    private int apoli$javaQuickChargeSounds(Enchantment enchantment, ItemStack stack, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, stack);
    }

    @ModifyVariable(method = "tryLoadProjectiles", at = @At("STORE"), ordinal = 1)
    private static int apoli$projectileCount(int count, @Local(argsOnly = true) LivingEntity shooter, @Local(argsOnly = true) ItemStack crossbow) {
        if (!EnchantmentEngine.active() || !(shooter.level() instanceof ServerLevel serverLevel)) return count;
        return EnchantmentEngine.processProjectileCount(serverLevel, crossbow, shooter, count);
    }

    @WrapOperation(method = "loadProjectile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack apoli$ammoUse(ItemStack ammo, int amount, Operation<ItemStack> original, @Local(argsOnly = true) LivingEntity shooter,
                                           @Local(argsOnly = true, ordinal = 0) ItemStack crossbow) {
        if (!EnchantmentEngine.active()) return original.call(ammo, amount);
        if (!(shooter.level() instanceof ServerLevel serverLevel)) return EnchantmentHooks.intangible(ammo.copyWithCount(1));
        int use = EnchantmentEngine.processAmmoUse(serverLevel, crossbow, ammo, amount);
        if (use == 0) return EnchantmentHooks.intangible(ammo.copyWithCount(1));
        if (use > ammo.getCount()) return ItemStack.EMPTY;
        return original.call(ammo, use);
    }

    @WrapWithCondition(method = "loadProjectile", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/CrossbowItem;addChargedProjectile(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V"))
    private static boolean apoli$skipEmptyProjectile(ItemStack crossbow, ItemStack projectile) {
        return !projectile.isEmpty();
    }

    @ModifyReturnValue(method = "tryLoadProjectiles", at = @At("RETURN"))
    private static boolean apoli$loadedAny(boolean loaded, @Local(argsOnly = true) ItemStack crossbow) {
        return loaded && (!EnchantmentEngine.active() || !CrossbowItemInvoker.apoli$getChargedProjectiles(crossbow).isEmpty());
    }

    @WrapOperation(method = "loadProjectile", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack apoli$intangibleCopy(ItemStack ammo, Operation<ItemStack> original) {
        ItemStack copy = original.call(ammo);
        return EnchantmentEngine.active() ? EnchantmentHooks.intangible(copy) : copy;
    }

    @WrapOperation(method = "getArrow", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ArrowItem;createArrow(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/entity/projectile/AbstractArrow;"))
    private static AbstractArrow apoli$spawnArrow(ArrowItem item, Level level, ItemStack ammo, LivingEntity shooter, Operation<AbstractArrow> original,
                                                  @Local(argsOnly = true, ordinal = 0) ItemStack crossbow) {
        boolean intangible = EnchantmentHooks.takeIntangible(ammo);
        AbstractArrow arrow = original.call(item, level, ammo, shooter);
        if (intangible) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        if (EnchantmentEngine.active() && level instanceof ServerLevel serverLevel) EnchantmentHooks.arrowSpawned(serverLevel, arrow, crossbow, ammo);
        return arrow;
    }

    @WrapOperation(method = "shootProjectile", at = @At(value = "NEW",
        target = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;DDDZ)Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;"))
    private static net.minecraft.world.entity.projectile.FireworkRocketEntity apoli$tangibleRocket(Level level, ItemStack rocket, net.minecraft.world.entity.Entity shooter,
                                                                                                  double x, double y, double z, boolean shotAtAngle,
                                                                                                  Operation<net.minecraft.world.entity.projectile.FireworkRocketEntity> original) {
        EnchantmentHooks.takeIntangible(rocket);
        return original.call(level, rocket, shooter, x, y, z, shotAtAngle);
    }

    @WrapWithCondition(method = "shootProjectile", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
        target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;pickup:Lnet/minecraft/world/entity/projectile/AbstractArrow$Pickup;"))
    private static boolean apoli$spreadPickup(AbstractArrow arrow, AbstractArrow.Pickup pickup) {
        return !EnchantmentHooks.spreadShot();
    }

    @Inject(method = "performShooting", at = @At("HEAD"), cancellable = true)
    private static void apoli$projectileSpread(Level level, LivingEntity shooter, InteractionHand hand, ItemStack crossbow, float power, float inaccuracy, CallbackInfo ci) {
        if (!EnchantmentEngine.active() || !(level instanceof ServerLevel serverLevel)) return;
        List<ItemStack> projectiles = CrossbowItemInvoker.apoli$getChargedProjectiles(crossbow);
        int count = projectiles.size();
        if (count <= 1) return;
        float spread = EnchantmentEngine.processProjectileSpread(serverLevel, crossbow, shooter, 0.0F);
        if (count == 3 && spread == 10.0F) return;
        ci.cancel();
        float step = 2.0F * spread / (count - 1);
        float offset = (count - 1) % 2 * step / 2.0F;
        float sign = 1.0F;
        boolean creative = shooter instanceof Player player && player.getAbilities().instabuild;
        EnchantmentHooks.spreadShot(true);
        try {
            for (int index = 0; index < count; index++) {
                ItemStack ammo = projectiles.get(index);
                if (ammo.isEmpty()) continue;
                float angle = offset + sign * ((index + 1) / 2) * step;
                sign = -sign;
                float pitch = index == 0 ? 1.0F : CrossbowItemInvoker.apoli$getRandomShotPitch((index & 1) == 1, shooter.getRandom());
                CrossbowItemInvoker.apoli$shootProjectile(level, shooter, hand, crossbow, ammo, pitch, creative, power, inaccuracy, angle);
                if (crossbow.isEmpty()) break;
            }
        } finally {
            EnchantmentHooks.spreadShot(false);
        }
        CrossbowItemInvoker.apoli$onCrossbowShot(level, shooter, crossbow);
    }

    @ModifyReturnValue(method = "getChargeDuration", at = @At("RETURN"))
    private static int apoli$chargeTime(int ticks, @Local(argsOnly = true) ItemStack crossbow) {
        if (!EnchantmentEngine.active()) return ticks;
        return Mth.floor(EnchantmentEngine.modifyCrossbowChargingTime(crossbow, APOLI$CHARGE_RANDOM, ticks / 20.0F) * 20.0F);
    }

    @WrapOperation(method = "onUseTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/CrossbowItem;getStartSound(I)Lnet/minecraft/sounds/SoundEvent;"))
    private SoundEvent apoli$startSound(CrossbowItem item, int level, Operation<SoundEvent> original, @Local(argsOnly = true) ItemStack crossbow,
                                        @Share("apoli$sounds") LocalRef<EnchantmentEffectComponents.ChargingSounds> sounds) {
        SoundEvent java = original.call(item, level);
        if (!EnchantmentEngine.active()) return java;
        Optional<EnchantmentEffectComponents.ChargingSounds> picked = EnchantmentEngine.pickHighestLevel(crossbow, EnchantmentEffectComponents.CROSSBOW_CHARGING_SOUNDS);
        if (picked.isEmpty()) return java;
        sounds.set(picked.get());
        return picked.get().start().map(Holder::value).orElse(null);
    }

    @ModifyVariable(method = "onUseTick", at = @At("STORE"), ordinal = 1)
    private SoundEvent apoli$midSound(SoundEvent mid, @Share("apoli$sounds") LocalRef<EnchantmentEffectComponents.ChargingSounds> sounds) {
        EnchantmentEffectComponents.ChargingSounds picked = sounds.get();
        return picked == null ? mid : picked.mid().map(Holder::value).orElse(null);
    }

    @WrapWithCondition(method = "onUseTick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private boolean apoli$skipMissingSound(Level level, Player player, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch) {
        return sound != null;
    }

    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void apoli$endSound(Level level, Player player, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch,
                                Operation<Void> original, @Local(argsOnly = true) ItemStack crossbow) {
        if (EnchantmentEngine.active()) {
            Optional<EnchantmentEffectComponents.ChargingSounds> picked = EnchantmentEngine.pickHighestLevel(crossbow, EnchantmentEffectComponents.CROSSBOW_CHARGING_SOUNDS);
            if (picked.isPresent()) {
                Optional<Holder<SoundEvent>> end = picked.get().end();
                if (end.isEmpty()) return;
                sound = end.get().value();
            }
        }
        original.call(level, player, x, y, z, sound, source, volume, pitch);
    }
}
