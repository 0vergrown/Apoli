package dev.overgrown.apoli.compat.tacz;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.api.event.common.GunFinishReloadEvent;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import com.tacz.guns.api.event.common.GunMeleeEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import dev.overgrown.apoli.compat.gun.GunConfigs.ReloadPhase;
import dev.overgrown.apoli.compat.gun.GunHit;
import dev.overgrown.apoli.compat.gun.GunPowers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

public final class TaczCompat {
    private TaczCompat() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityHurtByGunEvent.Pre.class, TaczCompat::onHurt);
        NeoForge.EVENT_BUS.addListener(EntityHurtByGunEvent.Post.class, event -> {
            if (!event.getLogicalSide().isServer()) return;
            GunHit.end();
            GunPowers.onHit(event.getAttacker(), event.getHurtEntity(), event.getGunId(), event.isHeadShot(), false);
        });
        // TaCZ sends this instead of the hurt event when the bullet kills.
        NeoForge.EVENT_BUS.addListener(EntityKillByGunEvent.class, event -> {
            if (!event.getLogicalSide().isServer()) return;
            GunHit.end();
            GunPowers.onHit(event.getAttacker(), event.getKilledEntity(), event.getGunId(), event.isHeadShot(), true);
        });
        NeoForge.EVENT_BUS.addListener(GunReloadEvent.class, event -> {
            if (blocks(event.getEntity(), GunPowers.PREVENT_GUN_RELOAD, event.getGunItemStack())) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(GunMeleeEvent.class, event -> {
            if (blocks(event.getShooter(), GunPowers.PREVENT_GUN_MELEE, event.getGunItemStack())) event.setCanceled(true);
        });
        // Last, and not for cancelled events, so a reload or melee that was blocked runs nothing.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, GunReloadEvent.class, event -> {
            if (event.getLogicalSide().isServer()) reload(event.getEntity(), event.getGunItemStack(), ReloadPhase.START);
        });
        NeoForge.EVENT_BUS.addListener(GunFinishReloadEvent.class, event -> {
            if (event.getLogicalSide().isServer()) reload(event.getEntity(), event.getGunItemStack(), ReloadPhase.FINISH);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, GunMeleeEvent.class, event -> {
            if (event.getLogicalSide().isServer()) {
                GunPowers.onUse(GunPowers.ACTION_ON_GUN_MELEE, event.getShooter(), event.getGunItemStack(), TaczGuns.gunId(event.getGunItemStack()));
            }
        });
        TaczStats.init();
        NeoForge.EVENT_BUS.addListener(GunShootEvent.class, TaczCompat::onShoot);
        NeoForge.EVENT_BUS.addListener(GunFirePostEvent.class, TaczCompat::onFired);
        NeoForge.EVENT_BUS.addListener(AmmoHitBlockEvent.class, TaczCompat::onBlockHit);
    }

    private static void onHurt(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide().isClient()) return;
        LivingEntity attacker = event.getAttacker();
        Entity target = event.getHurtEntity();
        ResourceLocation gun = event.getGunId();
        boolean headshot = event.isHeadShot();
        event.setBaseAmount(GunPowers.modifyDamage(attacker, target, gun, headshot, event.getBaseAmount()));
        if (headshot) {
            event.setHeadshotMultiplier((float) GunPowers.modifyHeadshot(attacker, target, gun, event.getHeadshotMultiplier()));
        }
        GunHit.begin(gun, headshot, attacker, event.getBullet());
    }

    private static void onShoot(GunShootEvent event) {
        if (blocks(event.getShooter(), GunPowers.PREVENT_GUN_FIRE, event.getGunItemStack())) event.setCanceled(true);
    }

    private static boolean blocks(LivingEntity entity, ResourceLocation type, ItemStack gunStack) {
        return GunPowers.blocks(entity, type, TaczGuns.gunId(gunStack));
    }

    private static void reload(LivingEntity entity, ItemStack gunStack, ReloadPhase phase) {
        GunPowers.onReload(entity, gunStack, TaczGuns.gunId(gunStack), phase);
    }

    private static void onFired(GunFirePostEvent event) {
        if (!event.getLogicalSide().isServer() || event.getShooter() == null) return;
        GunPowers.onFire(event.getShooter(), event.getGunItemStack(), TaczGuns.gunId(event.getGunItemStack()));
    }

    private static void onBlockHit(AmmoHitBlockEvent event) {
        EntityKineticBullet ammo = event.getAmmo();
        if (ammo == null || event.getLevel().isClientSide() || !(ammo.getOwner() instanceof LivingEntity shooter)) return;
        GunPowers.onBlockHit(shooter, ammo.getGunId(), event.getLevel(), event.getHitResult().getBlockPos());
    }
}
