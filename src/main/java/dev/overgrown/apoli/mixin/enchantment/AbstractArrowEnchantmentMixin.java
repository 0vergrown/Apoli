package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import dev.overgrown.apoli.enchantment.ArrowWeaponAccess;
import dev.overgrown.apoli.enchantment.EnchantmentEngine;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowEnchantmentMixin extends Projectile implements ArrowWeaponAccess {
    @Unique
    private static final String APOLI$WEAPON = "apoli:weapon";

    @Unique
    @Nullable
    private ItemStack apoli$weapon;

    private AbstractArrowEnchantmentMixin(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    @Shadow
    protected abstract ItemStack getPickupItem();

    @Override
    @Nullable
    public ItemStack apoli$weapon() {
        return this.apoli$weapon;
    }

    @Override
    public void apoli$setWeapon(@Nullable ItemStack weapon) {
        this.apoli$weapon = weapon;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void apoli$saveWeapon(CompoundTag tag, CallbackInfo ci) {
        if (this.apoli$weapon != null && !this.apoli$weapon.isEmpty()) tag.put(APOLI$WEAPON, this.apoli$weapon.save(new CompoundTag()));
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void apoli$loadWeapon(CompoundTag tag, CallbackInfo ci) {
        this.apoli$weapon = tag.contains(APOLI$WEAPON, Tag.TAG_COMPOUND) ? ItemStack.of(tag.getCompound(APOLI$WEAPON)) : null;
    }

    @ModifyExpressionValue(method = "onHitEntity", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;baseDamage:D"))
    private double apoli$enchantedDamage(double damage, @Local(argsOnly = true) EntityHitResult hit) {
        ItemStack weapon = this.apoli$weapon;
        if (weapon == null || !EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return damage;
        Entity owner = this.getOwner();
        DamageSource source = this.damageSources().arrow((AbstractArrow) (Object) this, owner == null ? this : owner);
        return EnchantmentEngine.modifyDamage(serverLevel, weapon, hit.getEntity(), source, (float) damage);
    }

    @ModifyExpressionValue(method = "onHitEntity", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, ordinal = 0,
        target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;knockback:I"))
    private int apoli$enchantedKnockback(int java, @Local LivingEntity target, @Local DamageSource source,
                                         @Share("apoli$knockback") LocalFloatRef knockback) {
        float value = java;
        ItemStack weapon = this.apoli$weapon;
        if (weapon != null && EnchantmentEngine.active() && this.level() instanceof ServerLevel serverLevel) {
            value += EnchantmentEngine.modifyKnockback(serverLevel, weapon, target, source, 0.0F);
        }
        knockback.set(value);
        return Mth.ceil(value);
    }

    @ModifyExpressionValue(method = "onHitEntity", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, ordinal = 1,
        target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;knockback:I"))
    private int apoli$wholeKnockback(int java, @Share("apoli$knockback") LocalFloatRef knockback) {
        return Mth.ceil(knockback.get());
    }

    @ModifyArg(method = "onHitEntity", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"))
    private double apoli$knockbackStrength(double strength, @Share("apoli$knockback") LocalFloatRef knockback) {
        float value = knockback.get();
        return strength * (value / Mth.ceil(value));
    }

    @Inject(method = "onHitEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;doPostHurtEffects(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void apoli$postAttack(EntityHitResult hit, CallbackInfo ci, @Local LivingEntity target, @Local DamageSource source) {
        if (EnchantmentEngine.active() && this.level() instanceof ServerLevel serverLevel) {
            EnchantmentEngine.doPostAttackEffectsWithItemSource(serverLevel, target, source, this.apoli$weapon);
        }
    }

    @Inject(method = "onHitBlock", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void apoli$hitBlock(BlockHitResult hit, CallbackInfo ci) {
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return;
        ItemStack weapon = EnchantmentHooks.weaponOf(this);
        if (weapon == null || weapon.isEmpty()) return;
        BlockPos pos = hit.getBlockPos();
        Vec3 location = hit.getLocation();
        Vec3 clamped = new Vec3(
            Mth.clamp(location.x, pos.getX() + 1.0E-5F, pos.getX() + 1.0 - 1.0E-5F),
            Mth.clamp(location.y, pos.getY() + 1.0E-5F, pos.getY() + 1.0 - 1.0E-5F),
            Mth.clamp(location.z, pos.getZ() + 1.0E-5F, pos.getZ() + 1.0 - 1.0E-5F));
        LivingEntity owner = this.getOwner() instanceof LivingEntity living ? living : null;
        Consumer<Item> onBreak = (Object) this instanceof ThrownTrident ? item -> this.kill() : item -> this.apoli$weapon = null;
        EnchantmentEngine.onHitBlock(serverLevel, weapon, owner, this, null, clamped, serverLevel.getBlockState(pos), onBreak);
    }

    @WrapOperation(method = "setEnchantmentEffectsFromEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int apoli$javaMobArrowLevel(Enchantment enchantment, LivingEntity living, Operation<Integer> original) {
        return EnchantmentEngine.drives(enchantment) ? 0 : original.call(enchantment, living);
    }

    @Inject(method = "setEnchantmentEffectsFromEntity", at = @At("TAIL"))
    private void apoli$mobWeapon(LivingEntity shooter, float power, CallbackInfo ci) {
        if (!EnchantmentEngine.active() || !(this.level() instanceof ServerLevel serverLevel)) return;
        ItemStack weapon = EnchantmentHooks.rangedWeapon(shooter);
        if (!weapon.isEmpty()) EnchantmentHooks.arrowSpawned(serverLevel, (AbstractArrow) (Object) this, weapon, this.getPickupItem());
    }
}
