package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Mob.class)
public abstract class MobEnchantmentEngineMixin extends LivingEntity {
    private MobEnchantmentEngineMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @ModifyVariable(method = "dropCustomDeathLoot", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int apoli$javaLooting(int looting) {
        return EnchantmentEngine.drives(Enchantments.MOB_LOOTING) ? 0 : looting;
    }

    @ModifyExpressionValue(method = "dropCustomDeathLoot", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    private float apoli$equipmentDropRoll(float roll, @Local(argsOnly = true) DamageSource source, @Local(ordinal = 0) float chance) {
        if (chance == 0.0F || !EnchantmentEngine.active() || !(source.getEntity() instanceof LivingEntity attacker)
            || !(this.level() instanceof ServerLevel serverLevel)) return roll;
        return roll < EnchantmentEngine.processEquipmentDropChance(serverLevel, attacker, source, chance)
            ? Float.NEGATIVE_INFINITY : Float.POSITIVE_INFINITY;
    }

    @WrapOperation(method = {"enchantSpawnedWeapon", "enchantSpawnedArmor"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;enchantItem(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;IZ)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack apoli$mobSpawnEquipment(RandomSource random, ItemStack stack, int cost, boolean treasure, Operation<ItemStack> original,
                                              @Local(argsOnly = true) float special) {
        if (!EnchantmentEngine.active()) return original.call(random, stack, cost, treasure);
        EnchantmentHooks.applyProvider(EnchantmentHooks.MOB_SPAWN_EQUIPMENT, stack, random, special);
        return stack;
    }

    @WrapOperation(method = "doHurtTarget", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean apoli$enchantedDamage(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        if (EnchantmentEngine.active() && this.level() instanceof ServerLevel serverLevel) {
            amount = EnchantmentEngine.modifyDamage(serverLevel, this.getMainHandItem(), target, source, amount);
        }
        return original.call(target, source, amount);
    }

    @ModifyExpressionValue(method = "doHurtTarget", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/world/entity/Mob;getAttributeValue(Lnet/minecraft/world/entity/ai/attributes/Attribute;)D"))
    private double apoli$enchantedKnockback(double base, @Local(argsOnly = true) Entity target) {
        if (!(target instanceof LivingEntity) || !EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return base;
        DamageSource source = this.damageSources().mobAttack(this);
        return EnchantmentEngine.modifyKnockback(serverLevel, this.getMainHandItem(), target, source, (float) base);
    }

    @WrapOperation(method = "doHurtTarget", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getKnockbackBonus(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaKnockback(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.KNOCKBACK) ? 0 : original.call(living);
    }

    @WrapOperation(method = "doHurtTarget", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFireAspect(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaFireAspect(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.FIRE_ASPECT) ? 0 : original.call(living);
    }

    @WrapOperation(method = "maybeDisableShield", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getBlockEfficiency(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaShieldEfficiency(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.BLOCK_EFFICIENCY) ? 0 : original.call(living);
    }
}
