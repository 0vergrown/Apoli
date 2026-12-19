package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerEnchantmentEngineMixin extends LivingEntity {
    private PlayerEnchantmentEngineMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Unique
    private DamageSource apoli$attackSource(LocalRef<DamageSource> shared) {
        DamageSource source = shared.get();
        if (source == null) {
            source = this.damageSources().playerAttack((Player) (Object) this);
            shared.set(source);
        }
        return source;
    }

    @ModifyReturnValue(method = "createAttributes", at = @At("RETURN"))
    private static AttributeSupplier.Builder apoli$backportedPlayerAttributes(AttributeSupplier.Builder builder) {
        return ApoliAttributes.addPlayer(builder);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDamageBonus(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/MobType;)F"))
    private float apoli$enchantedDamage(ItemStack stack, MobType type, Operation<Float> original, @Local(argsOnly = true) Entity target,
                                        @Local(ordinal = 0) float base, @Share("apoli$source") LocalRef<DamageSource> source) {
        float bonus = original.call(stack, type);
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return bonus;
        return bonus + EnchantmentEngine.modifyDamage(serverLevel, stack, target, apoli$attackSource(source), base) - base;
    }

    @ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getKnockbackBonus(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$enchantedKnockback(int java, @Local(argsOnly = true) Entity target, @Share("apoli$source") LocalRef<DamageSource> source,
                                         @Share("apoli$knockback") LocalFloatRef remainder) {
        int level = EnchantmentEngine.drives(Enchantments.KNOCKBACK) ? 0 : java;
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return level;
        float extra = EnchantmentEngine.modifyKnockback(serverLevel, this.getMainHandItem(), target, apoli$attackSource(source), 0.0F);
        int whole = Mth.floor(extra);
        remainder.set(extra - whole);
        return level + whole;
    }

    @Definition(id = "knockback", local = @Local(type = int.class, ordinal = 0))
    @Expression("knockback > 0")
    @ModifyExpressionValue(method = "attack", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean apoli$fractionalKnockback(boolean original, @Local(type = int.class, ordinal = 0) int knockback,
                                              @Share("apoli$knockback") LocalFloatRef remainder) {
        return remainder.get() == 0.0F ? original : knockback + remainder.get() > 0.0F;
    }

    @ModifyArg(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V", ordinal = 0), index = 0)
    private double apoli$knockbackStrength(double strength, @Share("apoli$knockback") LocalFloatRef remainder) {
        return strength + remainder.get() * 0.5;
    }

    @ModifyArg(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"), index = 0)
    private double apoli$pushX(double x, @Share("apoli$knockback") LocalFloatRef remainder) {
        return x - Mth.sin(this.getYRot() * ((float) Math.PI / 180.0F)) * remainder.get() * 0.5F;
    }

    @ModifyArg(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;push(DDD)V"), index = 2)
    private double apoli$pushZ(double z, @Share("apoli$knockback") LocalFloatRef remainder) {
        return z + Mth.cos(this.getYRot() * ((float) Math.PI / 180.0F)) * remainder.get() * 0.5F;
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFireAspect(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaFireAspect(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.FIRE_ASPECT) ? 0 : original.call(living);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getSweepingDamageRatio(Lnet/minecraft/world/entity/LivingEntity;)F"))
    private float apoli$sweepingDamageRatio(LivingEntity living, Operation<Float> original) {
        float java = EnchantmentEngine.drives(Enchantments.SWEEPING_EDGE) ? 0.0F : original.call(living);
        return java + (float) ApoliAttributes.value(living, ApoliAttributes.SWEEPING_DAMAGE_RATIO);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean apoli$sweepEnchantments(LivingEntity target, DamageSource source, float amount, Operation<Boolean> original) {
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return original.call(target, source, amount);
        boolean hurt = original.call(target, source, EnchantmentEngine.modifyDamage(serverLevel, this.getMainHandItem(), target, source, amount));
        EnchantmentEngine.doPostAttackEffects(serverLevel, target, source);
        return hurt;
    }

    @Inject(method = "attack", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;doPostDamageEffects(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;)V"))
    private void apoli$postAttack(Entity target, CallbackInfo ci, @Share("apoli$source") LocalRef<DamageSource> source) {
        if (EnchantmentEngine.active() && this.level() instanceof ServerLevel serverLevel) {
            EnchantmentEngine.doPostAttackEffects(serverLevel, target, apoli$attackSource(source));
        }
    }

    @WrapOperation(method = "disableShield", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getBlockEfficiency(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaShieldEfficiency(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.BLOCK_EFFICIENCY) ? 0 : original.call(living);
    }

    @ModifyExpressionValue(method = "getDestroySpeed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Inventory;getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F"))
    private float apoli$miningEfficiency(float speed) {
        if (speed <= 1.0F) return speed;
        double extra = ApoliAttributes.value(this, ApoliAttributes.MINING_EFFICIENCY);
        return extra == 0.0 ? speed : speed + (float) extra;
    }

    @WrapOperation(method = "getDestroySpeed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getBlockEfficiency(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaEfficiency(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.BLOCK_EFFICIENCY) ? 0 : original.call(living);
    }

    @WrapOperation(method = "getDestroySpeed", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;hasAquaAffinity(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean apoli$submergedMining(LivingEntity living, Operation<Boolean> original, @Share("apoli$submerged") LocalBooleanRef submerged) {
        if (!EnchantmentEngine.drives(Enchantments.AQUA_AFFINITY) && original.call(living)) return true;
        submerged.set(true);
        return true;
    }

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float apoli$submergedMiningSpeed(float speed, @Share("apoli$submerged") LocalBooleanRef submerged) {
        return submerged.get() ? speed * (float) ApoliAttributes.value(this, ApoliAttributes.SUBMERGED_MINING_SPEED) : speed;
    }
}
