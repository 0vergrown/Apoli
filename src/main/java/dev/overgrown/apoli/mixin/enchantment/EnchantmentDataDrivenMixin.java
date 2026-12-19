package dev.overgrown.apoli.mixin.enchantment;

import dev.overgrown.apoli.enchantment.ApoliEnchantments;
import dev.overgrown.apoli.enchantment.DataEnchantment;
import dev.overgrown.apoli.enchantment.EnchantmentData;
import dev.overgrown.apoli.enchantment.EnchantmentDataAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ArrowDamageEnchantment;
import net.minecraft.world.item.enchantment.ArrowFireEnchantment;
import net.minecraft.world.item.enchantment.ArrowInfiniteEnchantment;
import net.minecraft.world.item.enchantment.ArrowKnockbackEnchantment;
import net.minecraft.world.item.enchantment.ArrowPiercingEnchantment;
import net.minecraft.world.item.enchantment.BindingCurseEnchantment;
import net.minecraft.world.item.enchantment.DamageEnchantment;
import net.minecraft.world.item.enchantment.DigDurabilityEnchantment;
import net.minecraft.world.item.enchantment.DiggingEnchantment;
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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({
    Enchantment.class,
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
})
public abstract class EnchantmentDataDrivenMixin {
    @Unique
    private EnchantmentData apoli$attached() {
        return ((EnchantmentDataAccess) this).apoli$data();
    }

    @Inject(method = "getRarity", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$rarity(CallbackInfoReturnable<Enchantment.Rarity> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(DataEnchantment.rarityFor(data.definition().weight()));
    }

    @Inject(method = "getMinLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$minLevel(CallbackInfoReturnable<Integer> cir) {
        if (apoli$attached() != null) cir.setReturnValue(1);
    }

    @Inject(method = "getMaxLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$maxLevel(CallbackInfoReturnable<Integer> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.definition().maxLevel());
    }

    @Inject(method = "getMinCost", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$minCost(int level, CallbackInfoReturnable<Integer> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.definition().minCost().calculate(level));
    }

    @Inject(method = "getMaxCost", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$maxCost(int level, CallbackInfoReturnable<Integer> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.definition().maxCost().calculate(level));
    }

    @Inject(method = "getDamageProtection", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$damageProtection(int level, DamageSource source, CallbackInfoReturnable<Integer> cir) {
        if (apoli$attached() != null) cir.setReturnValue(0);
    }

    @Inject(method = "getDamageBonus", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$damageBonus(int level, MobType mobType, CallbackInfoReturnable<Float> cir) {
        if (apoli$attached() != null) cir.setReturnValue(0.0F);
    }

    @Inject(method = "checkCompatibility", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$compatibility(Enchantment other, CallbackInfoReturnable<Boolean> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue((Object) this != other && !data.excludes(other));
    }

    @Inject(method = "getDescriptionId", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$descriptionId(CallbackInfoReturnable<String> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null && data.description().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translatable) {
            cir.setReturnValue(translatable.getKey());
        }
    }

    @Inject(method = "getFullname", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$fullname(int level, CallbackInfoReturnable<Component> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.fullname(level));
    }

    @Inject(method = "canEnchant", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$canEnchant(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.definition().isSupportedItem(stack));
    }

    @Inject(method = "doPostAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$postAttack(LivingEntity user, Entity target, int level, CallbackInfo ci) {
        if (apoli$attached() != null) ci.cancel();
    }

    @Inject(method = "doPostHurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$postHurt(LivingEntity user, Entity attacker, int level, CallbackInfo ci) {
        if (apoli$attached() != null) ci.cancel();
    }

    @Inject(method = "isTreasureOnly", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$treasure(CallbackInfoReturnable<Boolean> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.is(ApoliEnchantments.TREASURE));
    }

    @Inject(method = "isCurse", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$curse(CallbackInfoReturnable<Boolean> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.isCurse());
    }

    @Inject(method = "isTradeable", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$tradeable(CallbackInfoReturnable<Boolean> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.is(ApoliEnchantments.TRADEABLE));
    }

    @Inject(method = "isDiscoverable", at = @At("HEAD"), cancellable = true, require = 0)
    private void apoli$discoverable(CallbackInfoReturnable<Boolean> cir) {
        EnchantmentData data = apoli$attached();
        if (data != null) cir.setReturnValue(data.is(ApoliEnchantments.ON_RANDOM_LOOT));
    }
}
