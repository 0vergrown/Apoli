package dev.overgrown.apoli.mixin.enchantment;

import com.google.common.collect.Multimap;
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
import dev.overgrown.apoli.attribute.ApoliAttributes;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.LocationEffectsAccess;
import dev.overgrown.apoli.enchantment.effects.EnchantmentLocationBasedEffect;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.Set;

@Mixin(LivingEntity.class)
public abstract class LivingEntityEnchantmentEngineMixin extends Entity implements LocationEffectsAccess {
    @Unique
    private final Map<Enchantment, Set<EnchantmentLocationBasedEffect>> apoli$locationEffects = new Reference2ObjectArrayMap<>();

    @Unique
    @Nullable
    private Entity apoli$experienceKiller;

    private LivingEntityEnchantmentEngineMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Unique
    private LivingEntity apoli$self() {
        return (LivingEntity) (Object) this;
    }

    @Override
    public Map<Enchantment, Set<EnchantmentLocationBasedEffect>> apoli$activeLocationDependentEnchantments() {
        return this.apoli$locationEffects;
    }

    @Inject(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;baseTick()V"))
    private void apoli$tickEnchantments(CallbackInfo ci) {
        if (this.level() instanceof ServerLevel serverLevel) EnchantmentEngine.tickEffects(serverLevel, apoli$self());
    }

    @WrapOperation(method = {"onChangedBlock", "tryAddSoulSpeed", "getBlockSpeedFactor"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaMovementLevel(Enchantment enchantment, LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, living);
    }

    @Inject(method = "onChangedBlock", at = @At("TAIL"))
    private void apoli$locationChanged(BlockPos pos, CallbackInfo ci) {
        if (this.level() instanceof ServerLevel serverLevel) EnchantmentEngine.runLocationChangedEffects(serverLevel, apoli$self());
    }

    @ModifyReturnValue(method = "getBlockSpeedFactor", at = @At("RETURN"))
    private float apoli$movementEfficiency(float original) {
        double efficiency = ApoliAttributes.value(apoli$self(), ApoliAttributes.MOVEMENT_EFFICIENCY);
        return efficiency > 0.0 ? Mth.lerp((float) efficiency, original, 1.0F) : original;
    }

    @WrapOperation(method = "decreaseAirSupply", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getRespiration(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaRespiration(LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(Enchantments.RESPIRATION) ? 0 : original.call(living);
    }

    @ModifyReturnValue(method = "decreaseAirSupply", at = @At("RETURN"))
    private int apoli$oxygenBonus(int result, @Local(argsOnly = true) int air) {
        if (result == air) return result;
        double bonus = ApoliAttributes.value(apoli$self(), ApoliAttributes.OXYGEN_BONUS);
        return bonus > 0.0 && this.random.nextDouble() >= 1.0 / (bonus + 1.0) ? air : result;
    }

    @ModifyExpressionValue(method = "getDamageAfterMagicAbsorb", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDamageProtection(Ljava/lang/Iterable;Lnet/minecraft/world/damagesource/DamageSource;)I"))
    private int apoli$dataProtection(int java, @Local(argsOnly = true) DamageSource source,
                                     @Share("apoli$protection") LocalFloatRef total, @Share("apoli$override") LocalBooleanRef override) {
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return java;
        float extra = EnchantmentEngine.getDamageProtection(serverLevel, apoli$self(), source);
        if (extra == 0.0F) return java;
        total.set(java + extra);
        override.set(true);
        return java + extra > 0.0F ? 1 : 0;
    }

    @WrapOperation(method = "getDamageAfterMagicAbsorb", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float apoli$applyProtection(float amount, float protection, Operation<Float> original,
                                        @Share("apoli$protection") LocalFloatRef total, @Share("apoli$override") LocalBooleanRef override) {
        return original.call(amount, override.get() ? total.get() : protection);
    }

    @WrapOperation(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(FFF)F"))
    private float apoli$armorEffectiveness(float amount, float armor, float toughness, Operation<Float> original, @Local(argsOnly = true) DamageSource source) {
        float adjusted = EnchantmentEngine.damageAfterArmor(apoli$self(), source, amount, armor, toughness);
        return Float.isNaN(adjusted) ? original.call(amount, armor, toughness) : adjusted;
    }

    @WrapOperation(method = "canSpawnSoulSpeedParticle", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;hasSoulSpeed(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean apoli$javaSoulSpeedParticles(LivingEntity living, Operation<Boolean> original) {
        return !EnchantmentEngine.drives(Enchantments.SOUL_SPEED) && original.call(living);
    }

    @ModifyReturnValue(method = "createLivingAttributes", at = @At("RETURN"))
    private static AttributeSupplier.Builder apoli$backportedAttributes(AttributeSupplier.Builder builder) {
        return ApoliAttributes.addLiving(builder);
    }

    @WrapOperation(method = "dropAllDeathLoot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;dropExperience()V"))
    private void apoli$rememberKiller(LivingEntity living, Operation<Void> original, @Local(argsOnly = true) DamageSource source) {
        this.apoli$experienceKiller = source.getEntity();
        try {
            original.call(living);
        } finally {
            this.apoli$experienceKiller = null;
        }
    }

    @ModifyExpressionValue(method = "dropExperience", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getExperienceReward()I"))
    private int apoli$mobExperience(int experience) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return experience;
        return EnchantmentEngine.processMobExperience(serverLevel, this.apoli$experienceKiller, apoli$self(), experience);
    }

    @WrapOperation(method = "collectEquipmentChanges", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;getAttributeModifiers(Lnet/minecraft/world/entity/EquipmentSlot;)Lcom/google/common/collect/Multimap;", ordinal = 0))
    private Multimap<Attribute, AttributeModifier> apoli$stopLocationEffects(ItemStack stack, EquipmentSlot slot,
                                                                             Operation<Multimap<Attribute, AttributeModifier>> original) {
        Multimap<Attribute, AttributeModifier> modifiers = original.call(stack, slot);
        if (EnchantmentEngine.active()) {
            for (int n = modifiers.size(); n > 0; n--) EnchantmentEngine.stopLocationBasedEffects(stack, apoli$self(), slot);
        }
        return modifiers;
    }

    @ModifyReturnValue(method = "collectEquipmentChanges", at = @At("RETURN"))
    private Map<EquipmentSlot, ItemStack> apoli$runLocationEffects(Map<EquipmentSlot, ItemStack> changes) {
        if (changes == null || !EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return changes;
        for (Map.Entry<EquipmentSlot, ItemStack> entry : changes.entrySet()) {
            ItemStack stack = entry.getValue();
            if (stack.isEmpty()) continue;
            for (int n = stack.getAttributeModifiers(entry.getKey()).size(); n > 0; n--) {
                EnchantmentEngine.runLocationChangedEffects(serverLevel, stack, apoli$self(), entry.getKey());
            }
        }
        return changes;
    }

    @Definition(id = "getDepthStrider", method = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDepthStrider(Lnet/minecraft/world/entity/LivingEntity;)I")
    @Expression("(float) getDepthStrider(this)")
    @ModifyExpressionValue(method = "travel", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float apoli$waterMovementEfficiency(float original) {
        float java = EnchantmentEngine.drives(Enchantments.DEPTH_STRIDER) ? 0.0F : original;
        return java + 3.0F * (float) ApoliAttributes.value(apoli$self(), ApoliAttributes.WATER_MOVEMENT_EFFICIENCY);
    }
}
