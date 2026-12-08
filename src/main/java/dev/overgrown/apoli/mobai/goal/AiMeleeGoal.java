package dev.overgrown.apoli.mobai.goal;

import dev.overgrown.apoli.mobai.PlayerPilot;
import dev.overgrown.apoli.mobai.RouteBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * apoli:melee_attack. With an attack cooldown it hits that often; without one a player hits once their weapon is fully
 * charged, and a mob keeps its usual second between hits.
 */
public final class AiMeleeGoal extends MeleeAttackGoal {
    private final int cooldown;
    private final double speed;
    private long nextChase;
    // Kept across restarts: the goal stops and starts again as targets come and go.
    private long lastHit = Long.MIN_VALUE / 2;

    public AiMeleeGoal(PathfinderMob mob, double speed, boolean pauseWhenIdle, int cooldown) {
        super(mob, speed, pauseWhenIdle);
        this.cooldown = cooldown;
        this.speed = speed;
    }

    // Vanilla gives up once the path runs out (a knocked-back target) and only looks again a second later; a player keeps after it.
    @Override
    public boolean canContinueToUse() {
        if (super.canContinueToUse()) return true;
        LivingEntity target = mob.getTarget();
        return mob instanceof PlayerPilot && target != null && target.isAlive() && mob.canAttack(target);
    }

    // A path to a target knocked into the air can fail, and vanilla then waits most of a second; a player heads for the
    // ground under it instead.
    @Override
    public void tick() {
        super.tick();
        LivingEntity target = mob.getTarget();
        if (!(mob instanceof PlayerPilot pilot) || target == null || !mob.getNavigation().isDone() || pilot.canReach(target)) return;
        long now = mob.level().getGameTime();
        if (now < nextChase) return;
        nextChase = now + 4;
        BlockPos at = target.blockPosition();
        for (int i = 0; i < 4 && !RouteBlocks.solid(mob.level(), at.below()); i++) at = at.below();
        mob.getNavigation().moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, speed);
    }

    @Override
    protected void resetAttackCooldown() {
        super.resetAttackCooldown();
        lastHit = mob.level().getGameTime();
    }

    // 1.20.1 checks the cooldown field directly, so the attack check asks isTimeToAttack here.
    @Override
    protected void checkAndPerformAttack(LivingEntity target, double distSqr) {
        boolean inReach = mob instanceof PlayerPilot pilot ? pilot.canReach(target) : distSqr <= getAttackReachSqr(target);
        if (inReach && isTimeToAttack()) {
            resetAttackCooldown();
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(target);
        }
    }

    @Override
    protected boolean isTimeToAttack() {
        if (cooldown > 0) return mob.level().getGameTime() - lastHit >= cooldown;
        if (mob instanceof PlayerPilot pilot) {
            ServerPlayer player = pilot.player();
            if (player != null) return player.getAttackStrengthScale(0.5F) >= 1.0F;
        }
        return super.isTimeToAttack();
    }
}
