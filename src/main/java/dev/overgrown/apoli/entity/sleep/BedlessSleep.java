package dev.overgrown.apoli.entity.sleep;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.mixin.mobai.MobGoalsAccessor;
import dev.overgrown.apoli.mixin.sleep.FoxSleepingInvoker;
import dev.overgrown.apoli.network.payload.BedlessSleepS2C;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class BedlessSleep {
    private static final int TICKS_UNTIL_FORGOTTEN = 2;
    private static final double BODY_THICKNESS = 0.4;

    private static final Map<Integer, Sleeper> SERVER = new ConcurrentHashMap<>();
    private static final Map<Integer, Direction> CLIENT = new ConcurrentHashMap<>();

    private BedlessSleep() {}

    public static void start(LivingEntity entity, ServerLevel level, boolean replaceSpawnPoint, boolean force) {
        if (!canSleep(entity)) return;
        Sleeper sleeper = new Sleeper(entity, Rest.begin(chooseFacing(entity), level), replaceSpawnPoint, force);
        Sleeper previous = SERVER.put(entity.getId(), sleeper);
        if (entity instanceof ServerPlayer player) {
            Optional<Player.BedSleepingProblem> problem = player.startSleepInBed(player.blockPosition()).left();
            if (problem.isPresent()) {
                if (previous == null) SERVER.remove(player.getId());
                else SERVER.put(player.getId(), previous);
                Component message = problem.get().getMessage();
                if (message != null) player.displayClientMessage(message, true);
                return;
            }
            settle(player);
        } else {
            calm(entity, level);
            if (entity instanceof Fox fox) ((FoxSleepingInvoker) fox).apoli$setSleeping(true);
            else entity.startSleeping(entity.blockPosition());
            RestAttachment.set(entity, sleeper.rest);
        }
        ApoliNetwork.broadcastBedlessSleep(entity, new BedlessSleepS2C(entity.getId(), sleeper.rest.facing()));
    }

    public static @Nullable Direction facing(LivingEntity entity) {
        if (entity.level().isClientSide()) return CLIENT.isEmpty() ? null : CLIENT.get(entity.getId());
        Sleeper sleeper = sleeper(entity);
        return sleeper == null ? null : sleeper.rest.facing();
    }

    public static boolean active(LivingEntity entity) {
        return facing(entity) != null;
    }

    public static boolean holdsStill(LivingEntity entity) {
        return !SERVER.isEmpty() && sleeper(entity) != null;
    }

    public static boolean forced(LivingEntity entity) {
        Sleeper sleeper = sleeper(entity);
        return sleeper != null && sleeper.force && !sleeper.rest.over(entity.level());
    }

    public static boolean maySetSpawnPoint(LivingEntity entity) {
        Sleeper sleeper = sleeper(entity);
        return sleeper == null || sleeper.replaceSpawnPoint;
    }

    public static boolean settingSpawnPoint(LivingEntity entity) {
        Sleeper sleeper = sleeper(entity);
        return sleeper != null && sleeper.replaceSpawnPoint && !entity.isSleeping();
    }

    public static void onStopSleeping(LivingEntity entity) {
        Sleeper sleeper = sleeper(entity);
        if (sleeper == null) return;
        sleeper.awakeFor = 1;
        RestAttachment.clear(entity);
        if (entity instanceof Fox fox) ((FoxSleepingInvoker) fox).apoli$setSleeping(false);
    }

    public static void onLoad(Entity entity) {
        if (!(entity instanceof LivingEntity living) || living instanceof Player) return;
        Rest rest = RestAttachment.get(living);
        if (rest == null) return;
        if (!living.isSleeping()) {
            RestAttachment.clear(living);
            return;
        }
        SERVER.put(living.getId(), new Sleeper(living, rest, false, false));
        living.refreshDimensions();
    }

    public static void tick() {
        if (SERVER.isEmpty()) return;
        Iterator<Sleeper> sleepers = SERVER.values().iterator();
        while (sleepers.hasNext()) {
            Sleeper sleeper = sleepers.next();
            LivingEntity entity = sleeper.entity;
            boolean gone = entity.isRemoved();
            if (!gone && sleeper.awakeFor == 0 && entity.isSleeping()) {
                if (sleeper.force || !(entity instanceof Player)) sleepOn(sleeper, entity);
            } else if (gone || ++sleeper.awakeFor > TICKS_UNTIL_FORGOTTEN) {
                sleepers.remove();
                ApoliNetwork.broadcastBedlessSleep(entity, new BedlessSleepS2C(entity.getId(), null));
            }
        }
    }

    public static void syncTracking(Entity entity, ServerPlayer viewer, boolean tracking) {
        if (SERVER.isEmpty()) return;
        Sleeper sleeper = SERVER.get(entity.getId());
        if (sleeper == null || sleeper.entity != entity) return;
        ApoliNetwork.sendBedlessSleep(viewer,
            new BedlessSleepS2C(entity.getId(), tracking ? sleeper.rest.facing() : null));
    }

    public static void applyClient(int entityId, @Nullable Direction facing, @Nullable Level level) {
        Direction previous = facing == null ? CLIENT.remove(entityId) : CLIENT.put(entityId, facing);
        if (facing == null || previous != null || level == null) return;
        if (!(level.getEntity(entityId) instanceof LivingEntity entity) || !entity.isSleeping()) return;
        entity.refreshDimensions();
        if (!entity.isControlledByLocalInstance()) entity.setPos(entity.getPositionCodec().decode(0L, 0L, 0L));
    }

    public static void clearClient() {
        CLIENT.clear();
    }

    public static void clearServer() {
        SERVER.clear();
    }

    private static @Nullable Sleeper sleeper(LivingEntity entity) {
        if (SERVER.isEmpty() || entity.level().isClientSide()) return null;
        Sleeper sleeper = SERVER.get(entity.getId());
        return sleeper != null && sleeper.entity == entity && sleeper.awakeFor == 0 ? sleeper : null;
    }

    private static boolean canSleep(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.isSleeping()
            && !(entity instanceof ArmorStand) && !(entity instanceof EnderDragon);
    }

    private static void sleepOn(Sleeper sleeper, LivingEntity entity) {
        if (sleeper.rest.over(entity.level())) {
            if (entity instanceof Player player) player.stopSleepInBed(false, true);
            else entity.stopSleeping();
            return;
        }
        Rest next = sleeper.rest.advance(entity.level());
        if (next == sleeper.rest) return;
        sleeper.rest = next;
        if (!(entity instanceof Player)) RestAttachment.set(entity, next);
    }

    private static void settle(ServerPlayer player) {
        player.stopUsingItem();
        if (player.isFallFlying()) player.stopFallFlying();
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
    }

    @SuppressWarnings("unchecked")
    private static void calm(LivingEntity entity, ServerLevel level) {
        entity.stopUsingItem();
        entity.setJumping(false);
        entity.xxa = 0.0F;
        entity.yya = 0.0F;
        entity.zza = 0.0F;
        if (!(entity instanceof Mob mob)) return;
        mob.getNavigation().stop();
        mob.setTarget(null);
        mob.setAggressive(false);
        MobGoalsAccessor goals = (MobGoalsAccessor) mob;
        goals.apoli$goalSelector().getAvailableGoals().forEach(WrappedGoal::stop);
        goals.apoli$targetSelector().getAvailableGoals().forEach(WrappedGoal::stop);
        ((Brain<LivingEntity>) mob.getBrain()).stopAll(level, mob);
        if (mob.getMoveControl() instanceof FlyingMoveControl) mob.setNoGravity(false);
        if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
    }

    private static Direction chooseFacing(LivingEntity entity) {
        Direction ahead = Direction.fromYRot(entity.getYRot());
        Direction[] feet = {ahead, ahead.getClockWise(), ahead.getCounterClockWise(), ahead.getOpposite()};
        for (Direction direction : feet) {
            if (hasRoom(entity, direction)) return direction.getOpposite();
        }
        return ahead.getOpposite();
    }

    private static boolean hasRoom(LivingEntity entity, Direction feet) {
        double length = entity.getEyeHeight(Pose.STANDING);
        AABB body = new AABB(entity.position(),
            entity.position().add(feet.getStepX() * length, BODY_THICKNESS, feet.getStepZ() * length));
        return entity.level().noCollision(entity, body.inflate(BODY_THICKNESS / 2.0, 0.0, BODY_THICKNESS / 2.0));
    }

    private static final class Sleeper {
        private final LivingEntity entity;
        private final boolean replaceSpawnPoint;
        private final boolean force;
        private Rest rest;
        private int awakeFor;

        private Sleeper(LivingEntity entity, Rest rest, boolean replaceSpawnPoint, boolean force) {
            this.entity = entity;
            this.rest = rest;
            this.replaceSpawnPoint = replaceSpawnPoint;
            this.force = force;
        }
    }
}
