package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.overgrown.apoli.enchantment.EnchantmentDataAccess;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ArrowDamageEnchantment;
import net.minecraft.world.item.enchantment.ArrowFireEnchantment;
import net.minecraft.world.item.enchantment.ArrowInfiniteEnchantment;
import net.minecraft.world.item.enchantment.ArrowKnockbackEnchantment;
import net.minecraft.world.item.enchantment.ArrowPiercingEnchantment;
import net.minecraft.world.item.enchantment.BindingCurseEnchantment;
import net.minecraft.world.item.enchantment.DamageEnchantment;
import net.minecraft.world.item.enchantment.DigDurabilityEnchantment;
import net.minecraft.world.item.enchantment.DiggingEnchantment;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.FireAspectEnchantment;
import net.minecraft.world.item.enchantment.FishingSpeedEnchantment;
import net.minecraft.world.item.enchantment.FrostWalkerEnchantment;
import net.minecraft.world.item.enchantment.KnockbackEnchantment;
import net.minecraft.world.item.enchantment.LootBonusEnchantment;
import net.minecraft.world.item.enchantment.MendingEnchantment;
import net.minecraft.world.item.enchantment.MultiShotEnchantment;
import net.minecraft.world.item.enchantment.OxygenEnchantment;
import net.minecraft.world.item.enchantment.ProtectionEnchantment;
import net.minecraft.world.item.enchantment.QuickChargeEnchantment;
import net.minecraft.world.item.enchantment.SoulSpeedEnchantment;
import net.minecraft.world.item.enchantment.SweepingEdgeEnchantment;
import net.minecraft.world.item.enchantment.SwiftSneakEnchantment;
import net.minecraft.world.item.enchantment.ThornsEnchantment;
import net.minecraft.world.item.enchantment.TridentChannelingEnchantment;
import net.minecraft.world.item.enchantment.TridentImpalerEnchantment;
import net.minecraft.world.item.enchantment.TridentLoyaltyEnchantment;
import net.minecraft.world.item.enchantment.TridentRiptideEnchantment;
import net.minecraft.world.item.enchantment.UntouchingEnchantment;
import net.minecraft.world.item.enchantment.VanishingCurseEnchantment;
import net.minecraft.world.item.enchantment.WaterWalkerEnchantment;
import net.minecraft.world.item.enchantment.WaterWorkerEnchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {
    ArrowDamageEnchantment.class,
    ArrowFireEnchantment.class,
    ArrowInfiniteEnchantment.class,
    ArrowKnockbackEnchantment.class,
    ArrowPiercingEnchantment.class,
    BindingCurseEnchantment.class,
    DamageEnchantment.class,
    DigDurabilityEnchantment.class,
    DiggingEnchantment.class,
    FireAspectEnchantment.class,
    FishingSpeedEnchantment.class,
    FrostWalkerEnchantment.class,
    KnockbackEnchantment.class,
    LootBonusEnchantment.class,
    MendingEnchantment.class,
    MultiShotEnchantment.class,
    OxygenEnchantment.class,
    ProtectionEnchantment.class,
    QuickChargeEnchantment.class,
    SoulSpeedEnchantment.class,
    SweepingEdgeEnchantment.class,
    SwiftSneakEnchantment.class,
    ThornsEnchantment.class,
    TridentChannelingEnchantment.class,
    TridentImpalerEnchantment.class,
    TridentLoyaltyEnchantment.class,
    TridentRiptideEnchantment.class,
    UntouchingEnchantment.class,
    VanishingCurseEnchantment.class,
    WaterWalkerEnchantment.class,
    WaterWorkerEnchantment.class
}, priority = 100)
public abstract class VanillaEnchantmentOverridesMixin extends Enchantment {
    protected VanillaEnchantmentOverridesMixin(Rarity rarity, EnchantmentCategory category, EquipmentSlot[] slots) {
        super(rarity, category, slots);
    }

    @Unique
    private boolean apoli$driven() {
        return ((EnchantmentDataAccess) this).apoli$data() != null;
    }

    @ModifyReturnValue(method = "getMaxLevel", at = @At("RETURN"), require = 0)
    private int apoli$maxLevel(int original) {
        return apoli$driven() ? super.getMaxLevel() : original;
    }

    @ModifyReturnValue(method = "getMinCost", at = @At("RETURN"), require = 0)
    private int apoli$minCost(int original, int level) {
        return apoli$driven() ? super.getMinCost(level) : original;
    }

    @ModifyReturnValue(method = "getMaxCost", at = @At("RETURN"), require = 0)
    private int apoli$maxCost(int original, int level) {
        return apoli$driven() ? super.getMaxCost(level) : original;
    }

    @ModifyReturnValue(method = "getDamageProtection", at = @At("RETURN"), require = 0)
    private int apoli$damageProtection(int original, int level, DamageSource source) {
        return apoli$driven() ? super.getDamageProtection(level, source) : original;
    }

    @ModifyReturnValue(method = "getDamageBonus", at = @At("RETURN"), require = 0)
    private float apoli$damageBonus(float original, int level, MobType type) {
        return apoli$driven() ? super.getDamageBonus(level, type) : original;
    }

    @ModifyReturnValue(method = "checkCompatibility", at = @At("RETURN"), require = 0)
    private boolean apoli$compatibility(boolean original, Enchantment other) {
        return apoli$driven() ? super.checkCompatibility(other) : original;
    }

    @ModifyReturnValue(method = "canEnchant", at = @At("RETURN"), require = 0)
    private boolean apoli$canEnchant(boolean original, ItemStack stack) {
        return apoli$driven() ? super.canEnchant(stack) : original;
    }

    @ModifyReturnValue(method = "isTreasureOnly", at = @At("RETURN"), require = 0)
    private boolean apoli$treasure(boolean original) {
        return apoli$driven() ? super.isTreasureOnly() : original;
    }

    @ModifyReturnValue(method = "isCurse", at = @At("RETURN"), require = 0)
    private boolean apoli$curse(boolean original) {
        return apoli$driven() ? super.isCurse() : original;
    }

    @ModifyReturnValue(method = "isTradeable", at = @At("RETURN"), require = 0)
    private boolean apoli$tradeable(boolean original) {
        return apoli$driven() ? super.isTradeable() : original;
    }

    @ModifyReturnValue(method = "isDiscoverable", at = @At("RETURN"), require = 0)
    private boolean apoli$discoverable(boolean original) {
        return apoli$driven() ? super.isDiscoverable() : original;
    }

    @WrapWithCondition(method = "doPostAttack", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean apoli$postAttack(LivingEntity target, MobEffectInstance effect) {
        return !apoli$driven();
    }

    @ModifyExpressionValue(method = "doPostHurt", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/ThornsEnchantment;shouldHit(ILnet/minecraft/util/RandomSource;)Z"))
    private boolean apoli$postHurt(boolean original) {
        return original && !apoli$driven();
    }
}
