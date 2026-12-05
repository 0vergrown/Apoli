package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.Optional;

/**
 * Runs actions when the current target is between min_distance and max_distance (and passes the bi-entity condition),
 * then waits out its cooldown. With the look control it faces the target for its duration.
 */
public final class AiTargetActionGoal extends Goal {
    private final Mob mob;
    private final double min, max;
    private final boolean mustSee;
    private final Optional<BiEntityCondition> condition;
    private final Optional<EntityAction> entityAction;
    private final Optional<BiEntityAction> bientityAction;
    private final int cooldown, duration;
    private final boolean look;
    private LivingEntity target;
    private long readyAt;
    private int ticks;

    public AiTargetActionGoal(Mob mob, EnumSet<Goal.Flag> controls, double min, double max, boolean mustSee, Optional<BiEntityCondition> condition,
                               Optional<EntityAction> entityAction, Optional<BiEntityAction> bientityAction, int cooldown, int duration) {
        this.mob = mob;
        this.min = Math.max(0.0D, min);
        this.max = max;
        this.mustSee = mustSee;
        this.condition = condition;
        this.entityAction = entityAction;
        this.bientityAction = bientityAction;
        this.cooldown = Math.max(0, cooldown);
        this.duration = Math.max(0, duration);
        this.look = controls.contains(Goal.Flag.LOOK);
        setFlags(controls);
    }

    private boolean inRange(LivingEntity t) {
        if (t == null || !t.isAlive() || t.isRemoved()) return false;
        double d = Goals.actor(mob).distanceTo(t);
        return d >= min && d <= max;
    }

    @Override
    public boolean canUse() {
        if (mob.level().getGameTime() < readyAt) return false;
        LivingEntity t = mob.getTarget();
        if (!inRange(t) || (mustSee && !mob.getSensing().hasLineOfSight(t)) || !Goals.test(condition, mob, t)) return false;
        target = t;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return ticks < duration && target != null && target.isAlive() && !target.isRemoved();
    }

    @Override
    public void start() {
        ticks = 0;
        readyAt = mob.level().getGameTime() + cooldown;
        if (look) mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        Entity actor = Goals.actor(mob);
        try {
            entityAction.ifPresent(a -> a.run(EntityCtx.of(actor, mob.level())));
        } catch (RuntimeException ignored) {
        }
        try {
            bientityAction.ifPresent(a -> a.run(BiEntityCtx.of(actor, target, mob.level())));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void stop() {
        target = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        if (look && target != null) mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }
}
