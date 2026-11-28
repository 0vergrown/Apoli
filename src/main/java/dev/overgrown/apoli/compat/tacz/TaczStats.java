package dev.overgrown.apoli.compat.tacz;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.GunProperty;
import com.tacz.guns.api.event.common.AttachmentPropertyEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import dev.overgrown.apoli.compat.gun.GunConfigs.ModifyGun;
import dev.overgrown.apoli.compat.gun.GunPowers;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import dev.overgrown.apoli.power.PowerLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// modify_gun for TaCZ. Stats change where TaCZ works them out from the gun's attachments, on each side for itself. That
// happens when a gun is drawn or its attachments change, and here when the player's active modify_gun powers change.
final class TaczStats {
    private TaczStats() {}

    private record Applied(WeakReference<Player> player, int signature) {}

    private static final Map<UUID, Applied> SERVER = new ConcurrentHashMap<>();
    private static final Map<UUID, Applied> CLIENT = new ConcurrentHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(AttachmentPropertyEvent.class, TaczStats::onProperties);
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, event -> refresh(event.getEntity()));
    }

    private static void onProperties(AttachmentPropertyEvent event) {
        LivingEntity shooter = event.getShooter();
        if (!PowerLookup.holdsType(shooter, GunPowers.MODIFY_GUN)) return;
        ResourceLocation gun = TaczGuns.gunId(event.getGunItem());
        AttachmentCacheProperty cache = event.getCacheProperty();
        scale(cache, GunProperties.ADS_TIME, shooter, gun, ModifyGun::aimTime);
        scale(cache, GunProperties.AMMO_SPEED, shooter, gun, ModifyGun::bulletSpeed);
        scale(cache, GunProperties.ARMOR_IGNORE, shooter, gun, ModifyGun::armorIgnore);
        scale(cache, GunProperties.KNOCKBACK, shooter, gun, ModifyGun::knockback);
        scale(cache, GunProperties.EFFECTIVE_RANGE, shooter, gun, ModifyGun::effectiveRange);
        scale(cache, GunProperties.WEIGHT, shooter, gun, ModifyGun::weight);

        Integer pierce = cache.getCache(GunProperties.PIERCE);
        if (pierce != null) {
            double modified = GunPowers.modifyGun(shooter, gun, ModifyGun::pierce, pierce);
            cache.setCache(GunProperties.PIERCE, (int) Math.max(1L, Math.round(modified)));
        }

        // One map holds the spread of every stance, aiming included.
        Map<InaccuracyType, Float> spread = cache.getCache(GunProperties.INACCURACY);
        if (spread != null) {
            Map<InaccuracyType, Float> modified = new EnumMap<>(InaccuracyType.class);
            spread.forEach((stance, value) -> modified.put(stance, (float) GunPowers.modifyGun(shooter, gun,
                stance.isAim() ? ModifyGun::aimInaccuracy : ModifyGun::inaccuracy, value)));
            cache.setCache(GunProperties.INACCURACY, modified);
        }
    }

    private static void scale(AttachmentCacheProperty cache, GunProperty<Float> property, LivingEntity shooter, ResourceLocation gun,
                              Function<ModifyGun, List<AttributeModifier>> stat) {
        Float value = cache.getCache(property);
        if (value != null) cache.setCache(property, (float) GunPowers.modifyGun(shooter, gun, stat, value));
    }

    private static void refresh(Player player) {
        boolean client = player.level().isClientSide();
        if (client && !player.isLocalPlayer()) return;
        Map<UUID, Applied> all = client ? CLIENT : SERVER;
        Applied applied = all.get(player.getUUID());
        // A new player entity starts with stats TaCZ works out afresh.
        int before = applied != null && applied.player().get() == player ? applied.signature() : 0;
        if (before == 0 && !PowerLookup.holdsType(player, GunPowers.MODIFY_GUN)) return;
        if (IGun.getIGunOrNull(player.getMainHandItem()) == null) return;
        int now = signature(player);
        if (now == before) return;
        if (now == 0) all.remove(player.getUUID());
        else all.put(player.getUUID(), new Applied(new WeakReference<>(player), now));
        AttachmentPropertyManager.postChangeEvent(player, player.getMainHandItem());
    }

    // Changes with the set of active powers and with what their modifiers come to. 0 when there are none.
    private static int signature(Player player) {
        int[] hash = {0};
        GunPowers.active(player, GunPowers.MODIFY_GUN, ModifyGun.class, cfg -> {
            hash[0] = 31 * hash[0] + System.identityHashCode(cfg) + 1;
            for (List<AttributeModifier> mods : List.of(cfg.inaccuracy(), cfg.aimInaccuracy(), cfg.aimTime(), cfg.bulletSpeed(),
                cfg.armorIgnore(), cfg.knockback(), cfg.pierce(), cfg.effectiveRange(), cfg.weight())) {
                if (!mods.isEmpty()) hash[0] = 31 * hash[0] + Double.hashCode(AttributeModifierHelper.apply(1.0, mods, player));
            }
        });
        return hash[0];
    }
}
