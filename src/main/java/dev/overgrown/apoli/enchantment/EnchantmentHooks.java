package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.enchantment.providers.EnchantmentProvider;
import dev.overgrown.apoli.mixin.enchantment.EntityRandomAccessor;
import dev.overgrown.apoli.mixin.enchantment.ThrownTridentAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class EnchantmentHooks {
    public static final ResourceLocation MOB_SPAWN_EQUIPMENT = new ResourceLocation("mob_spawn_equipment");
    public static final ResourceLocation PILLAGER_SPAWN_CROSSBOW = new ResourceLocation("pillager_spawn_crossbow");
    public static final ResourceLocation RAID_PILLAGER_POST_WAVE_3 = new ResourceLocation("raid/pillager_post_wave_3");
    public static final ResourceLocation RAID_PILLAGER_POST_WAVE_5 = new ResourceLocation("raid/pillager_post_wave_5");
    public static final ResourceLocation RAID_VINDICATOR = new ResourceLocation("raid/vindicator");
    public static final ResourceLocation RAID_VINDICATOR_POST_WAVE_5 = new ResourceLocation("raid/vindicator_post_wave_5");
    public static final ResourceLocation ENDERMAN_LOOT_DROP = new ResourceLocation("enderman_loot_drop");

    private static final String INTANGIBLE = "apoli:intangible";
    private static final ThreadLocal<Boolean> SPREAD_SHOT = ThreadLocal.withInitial(() -> false);

    @Nullable
    private static volatile MinecraftServer server;

    private EnchantmentHooks() {}

    public static void attach(@Nullable MinecraftServer attached) {
        server = attached;
    }

    @Nullable
    public static ServerLevel overworld() {
        MinecraftServer current = server;
        return current == null ? null : current.overworld();
    }

    public static RandomSource random(Entity entity) {
        return ((EntityRandomAccessor) entity).apoli$random();
    }

    public static DamageSource attackSource(LivingEntity attacker, Entity target) {
        if (target instanceof LivingEntity living) {
            DamageSource last = living.getLastDamageSource();
            if (last != null && last.getEntity() == attacker) return last;
        }
        return attacker instanceof Player player ? attacker.damageSources().playerAttack(player) : attacker.damageSources().mobAttack(attacker);
    }

    @Nullable
    public static ItemStack weaponOf(@Nullable Entity direct) {
        if (direct instanceof ThrownTrident trident) return ((ThrownTridentAccessor) trident).apoli$tridentItem();
        if (direct instanceof AbstractArrow arrow) return ((ArrowWeaponAccess) arrow).apoli$weapon();
        if (direct instanceof LivingEntity living) return living.getMainHandItem();
        return null;
    }

    public static ItemStack rangedWeapon(LivingEntity shooter) {
        ItemStack main = shooter.getMainHandItem();
        if (main.getItem() instanceof ProjectileWeaponItem) return main;
        ItemStack off = shooter.getOffhandItem();
        return off.getItem() instanceof ProjectileWeaponItem ? off : main;
    }

    public static void arrowSpawned(ServerLevel level, AbstractArrow arrow, ItemStack weapon, ItemStack ammo) {
        if (weapon.isEmpty()) return;
        ArrowWeaponAccess access = (ArrowWeaponAccess) arrow;
        access.apoli$setWeapon(weapon.copy());
        int piercing = EnchantmentEngine.getPiercingCount(level, weapon, ammo);
        if (piercing > 0) arrow.setPierceLevel((byte) Math.min(Byte.MAX_VALUE, arrow.getPierceLevel() + piercing));
        EnchantmentEngine.onProjectileSpawned(level, weapon, arrow, item -> access.apoli$setWeapon(null));
    }

    public static ItemStack intangible(ItemStack ammo) {
        if (!ammo.isEmpty()) ammo.getOrCreateTag().putBoolean(INTANGIBLE, true);
        return ammo;
    }

    public static boolean takeIntangible(ItemStack ammo) {
        CompoundTag tag = ammo.getTag();
        if (tag == null || !tag.getBoolean(INTANGIBLE)) return false;
        tag.remove(INTANGIBLE);
        if (tag.isEmpty()) ammo.setTag(null);
        return true;
    }

    public static boolean spreadShot() {
        return SPREAD_SHOT.get();
    }

    public static void spreadShot(boolean active) {
        SPREAD_SHOT.set(active);
    }

    public static boolean hasProvider(ResourceLocation id) {
        return EnchantmentEngine.active() && EnchantmentRuntime.provider(id) != null;
    }

    public static boolean applyProvider(ResourceLocation id, ItemStack stack, RandomSource random, float specialMultiplier) {
        if (!EnchantmentEngine.active()) return false;
        EnchantmentProvider provider = EnchantmentRuntime.provider(id);
        if (provider == null) return false;
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        provider.enchant(stack, enchantments, random, specialMultiplier);
        EnchantmentHelper.setEnchantments(enchantments, stack);
        return true;
    }

    public static boolean applyProvider(ResourceLocation id, ItemStack stack, Map<Enchantment, Integer> enchantments, RandomSource random, float specialMultiplier) {
        if (!EnchantmentEngine.active()) return false;
        EnchantmentProvider provider = EnchantmentRuntime.provider(id);
        if (provider == null) return false;
        provider.enchant(stack, enchantments, random, specialMultiplier);
        return true;
    }
}
