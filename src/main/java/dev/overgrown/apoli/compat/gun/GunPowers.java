package dev.overgrown.apoli.compat.gun;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.client.ClientResolvedPowers;
import dev.overgrown.apoli.compat.ModCompat;
import dev.overgrown.apoli.compat.gun.power.GunPowerType;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import dev.overgrown.apoli.power.ApoliPowers;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.PowerContainer;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public final class GunPowers {
    private GunPowers() {}

    public static final ResourceLocation MODIFY_GUN_DAMAGE = Apoli.id("modify_gun_damage");
    public static final ResourceLocation MODIFY_GUN_DAMAGE_TAKEN = Apoli.id("modify_gun_damage_taken");
    public static final ResourceLocation MODIFY_HEAD_SHOT_DAMAGE = Apoli.id("modify_head_shot_damage");
    public static final ResourceLocation MODIFY_GUN_FIRE_RATE = Apoli.id("modify_gun_fire_rate");
    public static final ResourceLocation MODIFY_GUN_RECOIL = Apoli.id("modify_gun_recoil");
    public static final ResourceLocation PREVENT_AIM = Apoli.id("prevent_aim");
    public static final ResourceLocation PREVENT_GUN_FIRE = Apoli.id("prevent_gun_fire");
    public static final ResourceLocation ACTION_ON_GUN_FIRE = Apoli.id("action_on_gun_fire");
    public static final ResourceLocation ACTION_ON_GUN_BLOCK_HIT = Apoli.id("action_on_gun_block_hit");
    public static final ResourceLocation MODIFY_GUN = Apoli.id("modify_gun");
    public static final ResourceLocation PREVENT_GUN_RELOAD = Apoli.id("prevent_gun_reload");
    public static final ResourceLocation ACTION_ON_GUN_HIT = Apoli.id("action_on_gun_hit");
    public static final ResourceLocation ACTION_ON_GUN_KILL = Apoli.id("action_on_gun_kill");
    public static final ResourceLocation ACTION_ON_GUN_RELOAD = Apoli.id("action_on_gun_reload");
    // TaCZ only: Point Blank guns have no melee.
    public static final ResourceLocation PREVENT_GUN_MELEE = Apoli.id("prevent_gun_melee");
    public static final ResourceLocation ACTION_ON_GUN_MELEE = Apoli.id("action_on_gun_melee");

    public static void registerPowers() {
        PowerTypeRegistry.register(MODIFY_GUN_DAMAGE, new GunPowerType<>(GunConfigs.Damage.CODEC));
        PowerTypeRegistry.register(MODIFY_GUN_DAMAGE_TAKEN, new GunPowerType<>(GunConfigs.Damage.CODEC));
        PowerTypeRegistry.register(MODIFY_HEAD_SHOT_DAMAGE, new GunPowerType<>(GunConfigs.Headshot.CODEC));
        PowerTypeRegistry.register(MODIFY_GUN_FIRE_RATE, new GunPowerType<>(GunConfigs.Stat.CODEC));
        PowerTypeRegistry.register(MODIFY_GUN_RECOIL, new GunPowerType<>(GunConfigs.Stat.CODEC));
        PowerTypeRegistry.register(PREVENT_AIM, new GunPowerType<>(GunFilter.MAP_CODEC));
        PowerTypeRegistry.register(PREVENT_GUN_FIRE, new GunPowerType<>(GunConfigs.Prevent.CODEC, true));
        PowerTypeRegistry.register(PREVENT_GUN_RELOAD, new GunPowerType<>(GunConfigs.Prevent.CODEC, true));
        PowerTypeRegistry.register(ACTION_ON_GUN_FIRE, new GunPowerType<>(GunConfigs.Fire.CODEC));
        PowerTypeRegistry.register(ACTION_ON_GUN_BLOCK_HIT, new GunPowerType<>(GunConfigs.BlockHit.CODEC));
        PowerTypeRegistry.register(MODIFY_GUN, new GunPowerType<>(GunConfigs.ModifyGun.CODEC, true));
        PowerTypeRegistry.register(ACTION_ON_GUN_HIT, new GunPowerType<>(GunConfigs.Hit.CODEC));
        PowerTypeRegistry.register(ACTION_ON_GUN_KILL, new GunPowerType<>(GunConfigs.Hit.CODEC));
        PowerTypeRegistry.register(ACTION_ON_GUN_RELOAD, new GunPowerType<>(GunConfigs.Reload.CODEC));
        if (ModCompat.TACZ) {
            PowerTypeRegistry.register(PREVENT_GUN_MELEE, new GunPowerType<>(GunConfigs.Prevent.CODEC, true));
            PowerTypeRegistry.register(ACTION_ON_GUN_MELEE, new GunPowerType<>(GunConfigs.Fire.CODEC));
        }
    }

    public static float modifyDamage(@Nullable LivingEntity attacker, @Nullable Entity target, @Nullable ResourceLocation gun,
                                     boolean headshot, float base) {
        double value = base;
        if (attacker != null && PowerLookup.holdsType(attacker, MODIFY_GUN_DAMAGE)) {
            value = damage(attacker, MODIFY_GUN_DAMAGE, attacker, target, gun, headshot, value);
        }
        if (target instanceof LivingEntity victim && PowerLookup.holdsType(victim, MODIFY_GUN_DAMAGE_TAKEN)) {
            value = damage(victim, MODIFY_GUN_DAMAGE_TAKEN, attacker, target, gun, headshot, value);
        }
        return (float) value;
    }

    private static double damage(LivingEntity holder, ResourceLocation type, @Nullable Entity attacker, @Nullable Entity target,
                                 @Nullable ResourceLocation gun, boolean headshot, double value) {
        List<AttributeModifier> mods = new ArrayList<>(2);
        PowerLookup.forEach(holder, type, GunConfigs.Damage.class, cfg -> {
            if (!cfg.filter().test(gun)) return;
            if (cfg.headshot().isPresent() && cfg.headshot().get() != headshot) return;
            if (!bientity(cfg.bientityCondition().orElse(null), attacker, target, holder.level())) return;
            mods.addAll(AttributeModifierHelper.flatten(cfg.modifier(), cfg.modifiers()));
        });
        return mods.isEmpty() ? value : AttributeModifierHelper.apply(value, AttributeModifierHelper.ensureSorted(mods), holder);
    }

    public static double modifyHeadshot(@Nullable LivingEntity attacker, @Nullable Entity target, @Nullable ResourceLocation gun,
                                        double multiplier) {
        if (attacker == null || !PowerLookup.holdsType(attacker, MODIFY_HEAD_SHOT_DAMAGE)) return multiplier;
        List<AttributeModifier> mods = new ArrayList<>(2);
        PowerLookup.forEach(attacker, MODIFY_HEAD_SHOT_DAMAGE, GunConfigs.Headshot.class, cfg -> {
            if (!cfg.filter().test(gun)) return;
            if (!bientity(cfg.bientityCondition().orElse(null), attacker, target, attacker.level())) return;
            mods.addAll(AttributeModifierHelper.flatten(cfg.modifier(), cfg.modifiers()));
        });
        return mods.isEmpty() ? multiplier : AttributeModifierHelper.apply(multiplier, AttributeModifierHelper.ensureSorted(mods), attacker);
    }

    public static double modifyStat(@Nullable LivingEntity shooter, ResourceLocation type, @Nullable ResourceLocation gun, double value) {
        if (shooter == null || !PowerLookup.holdsType(shooter, type)) return value;
        List<AttributeModifier> mods = new ArrayList<>(2);
        PowerLookup.forEach(shooter, type, GunConfigs.Stat.class, cfg -> {
            if (cfg.filter().test(gun)) mods.addAll(AttributeModifierHelper.flatten(cfg.modifier(), cfg.modifiers()));
        });
        return mods.isEmpty() ? value : AttributeModifierHelper.apply(value, AttributeModifierHelper.ensureSorted(mods), shooter);
    }

    public static boolean prevents(@Nullable LivingEntity entity, ResourceLocation type, @Nullable ResourceLocation gun) {
        return entity != null && PowerLookup.holdsType(entity, type)
            && PowerLookup.anyActive(entity, type, GunFilter.class, filter -> filter.test(gun));
    }

    // Whether one of the entity's prevent_gun_* powers blocks this gun. Shows that power's message if it does.
    public static boolean blocks(@Nullable LivingEntity entity, ResourceLocation type, @Nullable ResourceLocation gun) {
        if (!PowerLookup.holdsType(entity, type)) return false;
        GunConfigs.Prevent[] found = new GunConfigs.Prevent[1];
        active(entity, type, GunConfigs.Prevent.class, cfg -> {
            if (cfg.filter().test(gun) && (found[0] == null || found[0].message().isEmpty())) found[0] = cfg;
        });
        if (found[0] == null) return false;
        if (found[0].message().isPresent() && entity instanceof Player player) {
            player.displayClientMessage(found[0].message().get(), true);
        }
        return true;
    }

    // Runs consumer on the entity's active powers of a type that resolves for the client. On the client only the local
    // player's are known, and the server has decided which are active.
    public static <C> void active(@Nullable LivingEntity entity, ResourceLocation type, Class<C> configClass, Consumer<C> consumer) {
        if (entity == null) return;
        if (!entity.level().isClientSide()) {
            PowerLookup.forEach(entity, type, configClass, consumer);
            return;
        }
        if (!(entity instanceof Player player) || !player.isLocalPlayer()) return;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return;
        List<ResourceLocation> powers = container.powersOfType(type);
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation id = powers.get(i);
            if (container.isSuppressed(id) || !ClientResolvedPowers.isActive(id)) continue;
            Power power = ApoliPowers.get(id);
            if (power != null && configClass.isInstance(power.config())) consumer.accept(configClass.cast(power.config()));
        }
    }

    // A modify_gun stat. Never goes below 0.
    public static double modifyGun(@Nullable LivingEntity shooter, @Nullable ResourceLocation gun,
                                   Function<GunConfigs.ModifyGun, List<AttributeModifier>> stat, double value) {
        if (!PowerLookup.holdsType(shooter, MODIFY_GUN)) return value;
        List<AttributeModifier> mods = new ArrayList<>(2);
        active(shooter, MODIFY_GUN, GunConfigs.ModifyGun.class, cfg -> {
            List<AttributeModifier> own = stat.apply(cfg);
            if (!own.isEmpty() && cfg.filter().test(gun)) mods.addAll(own);
        });
        if (mods.isEmpty()) return value;
        return Math.max(0.0, AttributeModifierHelper.apply(value, AttributeModifierHelper.ensureSorted(mods), shooter));
    }

    // Rolls the shooter's ammo_save_chance for one round. Several powers are separate chances.
    public static boolean savesAmmo(@Nullable LivingEntity shooter, @Nullable ResourceLocation gun) {
        if (shooter == null || !PowerLookup.holdsType(shooter, MODIFY_GUN)) return false;
        double[] used = {1.0};
        active(shooter, MODIFY_GUN, GunConfigs.ModifyGun.class, cfg -> {
            if (cfg.ammoSaveChance() > 0.0F && cfg.filter().test(gun)) used[0] *= 1.0 - cfg.ammoSaveChance();
        });
        return used[0] < 1.0 && shooter.getRandom().nextDouble() >= used[0];
    }

    public static void onHit(@Nullable LivingEntity attacker, @Nullable Entity target, @Nullable ResourceLocation gun,
                             boolean headshot, boolean killed) {
        if (attacker == null || target == null || attacker.level().isClientSide()) return;
        hit(ACTION_ON_GUN_HIT, attacker, target, gun, headshot);
        if (killed) hit(ACTION_ON_GUN_KILL, attacker, target, gun, headshot);
    }

    private static void hit(ResourceLocation type, LivingEntity attacker, Entity target, @Nullable ResourceLocation gun, boolean headshot) {
        if (!PowerLookup.holdsType(attacker, type)) return;
        Level level = attacker.level();
        PowerLookup.forEach(attacker, type, GunConfigs.Hit.class, cfg -> {
            if (!cfg.filter().test(gun)) return;
            if (cfg.headshot().isPresent() && cfg.headshot().get() != headshot) return;
            if (!bientity(cfg.bientityCondition().orElse(null), attacker, target, level)) return;
            cfg.bientityAction().ifPresent(action -> action.run(BiEntityCtx.of(attacker, target, level)));
        });
    }

    public static void onReload(@Nullable LivingEntity holder, ItemStack gunStack, @Nullable ResourceLocation gun, GunConfigs.ReloadPhase phase) {
        if (holder == null || holder.level().isClientSide() || !PowerLookup.holdsType(holder, ACTION_ON_GUN_RELOAD)) return;
        Level level = holder.level();
        PowerLookup.forEach(holder, ACTION_ON_GUN_RELOAD, GunConfigs.Reload.class, cfg -> {
            if (cfg.when() != phase || !cfg.filter().test(gun)) return;
            cfg.entityAction().ifPresent(action -> action.run(EntityCtx.of(holder, level)));
            cfg.itemAction().ifPresent(action -> action.run(new ItemCtx(gunStack, level, holder)));
        });
    }

    public static void onFire(LivingEntity shooter, ItemStack gunStack, @Nullable ResourceLocation gun) {
        onUse(ACTION_ON_GUN_FIRE, shooter, gunStack, gun);
    }

    public static void onUse(ResourceLocation type, LivingEntity shooter, ItemStack gunStack, @Nullable ResourceLocation gun) {
        if (shooter.level().isClientSide() || !PowerLookup.holdsType(shooter, type)) return;
        Level level = shooter.level();
        PowerLookup.forEach(shooter, type, GunConfigs.Fire.class, cfg -> {
            if (!cfg.filter().test(gun)) return;
            cfg.entityAction().ifPresent(action -> action.run(EntityCtx.of(shooter, level)));
            cfg.itemAction().ifPresent(action -> action.run(new ItemCtx(gunStack, level, shooter)));
        });
    }

    public static void onBlockHit(@Nullable LivingEntity shooter, @Nullable ResourceLocation gun, Level level, BlockPos pos) {
        if (shooter == null || level.isClientSide() || !PowerLookup.holdsType(shooter, ACTION_ON_GUN_BLOCK_HIT)) return;
        BlockState state = level.getBlockState(pos);
        PowerLookup.forEach(shooter, ACTION_ON_GUN_BLOCK_HIT, GunConfigs.BlockHit.class, cfg -> {
            if (!cfg.filter().test(gun)) return;
            BlockCtx ctx = new BlockCtx(pos, state, level, shooter);
            if (cfg.blockCondition().isPresent() && !cfg.blockCondition().get().test(ctx)) return;
            cfg.blockAction().ifPresent(action -> action.run(ctx));
            cfg.entityAction().ifPresent(action -> action.run(EntityCtx.of(shooter, level)));
        });
    }

    private static boolean bientity(@Nullable dev.overgrown.apoli.condition.BiEntityCondition condition, @Nullable Entity attacker,
                                    @Nullable Entity target, Level level) {
        if (condition == null) return true;
        return attacker != null && target != null && condition.test(BiEntityCtx.of(attacker, target, level));
    }
}
