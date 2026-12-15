package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.condition.BiEntityCondition;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.Optional;

public final class AiDefendGoal extends Goal {
    private final Mob mob;
    private final boolean owner;
    private final Optional<BiEntityCondition> protectCondition;
    private final double range;
    private final boolean attackers;
    private final boolean attacked;
    private final int interval;
    private final Optional<BiEntityCondition> condition;
    private LivingEntity ward;
    private int hurtStamp;
    private int hurtByStamp;
    private int nextWardScan;
    private int nextVictimScan;
    private LivingEntity target;

    public AiDefendGoal(Mob mob, boolean owner, Optional<BiEntityCondition> protectCondition, double range,
                        boolean attackers, boolean attacked, int interval, Optional<BiEntityCondition> condition) {
        this.mob = mob;
        this.owner = owner;
        this.protectCondition = protectCondition;
        this.range = range;
        this.attackers = attackers;
        this.attacked = attacked;
        this.interval = Math.max(1, interval);
        this.condition = condition;
        setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    private LivingEntity findWard() {
        boolean due = mob.tickCount >= nextWardScan;
        if (due) nextWardScan = mob.tickCount + interval;
        if (ward != null && ward.isAlive() && ward.level() == mob.level() && mob.distanceToSqr(ward) <= range * range * 4.0D) {
            if (!due || Goals.test(protectCondition, mob, ward)) return ward;
        }
        LivingEntity found;
        if (owner) {
            Entity o = mob instanceof OwnableEntity t ? t.getOwner() : null;
            found = o instanceof LivingEntity l && l.isAlive() && l.level() == mob.level() && Goals.test(protectCondition, mob, l) ? l : null;
        } else {
            found = due ? Goals.nearest(mob, range, e -> Goals.test(protectCondition, mob, e)) : null;
        }
        if (found != ward) {
            ward = found;
            if (found != null) {
                hurtStamp = found.getLastHurtMobTimestamp();
                hurtByStamp = found.getLastHurtByMobTimestamp();
            }
        }
        return ward;
    }

    private boolean usable(LivingEntity other, LivingEntity protectedEntity) {
        return other != mob && other != protectedEntity && other.isAlive() && other.canBeSeenByAnyone()
            && mob.canAttack(other) && Goals.test(condition, mob, other);
    }

    @Override
    public boolean canUse() {
        LivingEntity protectedEntity = findWard();
        if (protectedEntity == null) return false;
        if (attackers) {
            LivingEntity attacker = protectedEntity.getLastHurtByMob();
            int stamp = protectedEntity.getLastHurtByMobTimestamp();
            if (attacker != null && stamp != hurtByStamp && usable(attacker, protectedEntity)) {
                hurtByStamp = stamp;
                target = attacker;
                return true;
            }
        }
        if (attacked) {
            LivingEntity victim = protectedEntity.getLastHurtMob();
            int stamp = protectedEntity.getLastHurtMobTimestamp();
            if (victim != null && stamp != hurtStamp && usable(victim, protectedEntity)) {
                hurtStamp = stamp;
                target = victim;
                return true;
            }
            if (mob.tickCount >= nextVictimScan) {
                nextVictimScan = mob.tickCount + interval;
                LivingEntity hurt = Goals.nearest(mob, range,
                    e -> e.getLastHurtByMob() == protectedEntity && e != mob.getTarget() && usable(e, protectedEntity));
                if (hurt != null) {
                    target = hurt;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t == target && t.isAlive() && t.canBeSeenByAnyone() && mob.canAttack(t)
            && mob.distanceToSqr(t) <= range * range * 4.0D;
    }

    @Override
    public void start() {
        mob.setTarget(target);
    }

    @Override
    public void stop() {
        if (mob.getTarget() == target) mob.setTarget(null);
        target = null;
    }
}
