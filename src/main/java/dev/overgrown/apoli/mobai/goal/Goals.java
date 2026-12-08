package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerPilot;
import net.minecraft.world.entity.Entity;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

final class Goals {
    private Goals() {}

    /** Who a goal's conditions and actions are about: the player, for a player's stand-in. */
    static Entity actor(Mob mob) {
        return mob instanceof PlayerPilot p && p.player() != null ? p.player() : mob;
    }

    /** Moves the mob, or the player a stand-in stands for. */
    static void teleport(Mob mob, double x, double y, double z) {
        if (mob instanceof PlayerPilot p && p.player() != null) p.player().teleportTo(x, y, z);
        else mob.moveTo(x, y, z, mob.getYRot(), mob.getXRot());
    }

    static boolean test(Optional<BiEntityCondition> condition, Mob mob, LivingEntity other) {
        if (condition.isEmpty()) return true;
        try {
            return condition.get().test(BiEntityCtx.of(actor(mob), other, mob.level()));
        } catch (RuntimeException e) {
            return false;
        }
    }

    static LivingEntity nearest(Mob mob, double range, Predicate<LivingEntity> filter) {
        Entity self = actor(mob);
        List<LivingEntity> list = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(range),
            e -> e != mob && e != self && e.isAlive() && e.canBeSeenByAnyone());
        LivingEntity best = null;
        double bestDist = range * range;
        for (LivingEntity e : list) {
            double d = mob.distanceToSqr(e);
            if (d <= bestDist && filter.test(e)) {
                best = e;
                bestDist = d;
            }
        }
        return best;
    }
}
