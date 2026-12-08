package dev.overgrown.apoli.mobai;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.overgrown.apoli.Apoli;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The stand-in that runs a player's apoli:mob_ai goals. It is never added to the world: it stands where the player is,
 * sees what they see, and its path, steps and gaze are turned into the player's key presses by {@link PlayerAi}.
 * Attacks it makes are the player's own.
 */
public final class PlayerPilot extends PathfinderMob {
    public static final EntityType<PlayerPilot> TYPE = EntityType.Builder.<PlayerPilot>of(PlayerPilot::new, MobCategory.MISC)
        .sized(0.6F, 1.8F).noSummon().noSave().clientTrackingRange(0).build("apoli:player_pilot");

    public static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, Apoli.id("player_pilot"), TYPE);
        FabricDefaultAttributeRegistry.register(TYPE, PathfinderMob.createMobAttributes()
            .add(Attributes.MOVEMENT_SPEED, 0.1D).add(Attributes.FOLLOW_RANGE, 32.0D).add(Attributes.ATTACK_DAMAGE, 1.0D));
    }

    @Nullable ServerPlayer player;

    public PlayerPilot(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation ground) ground.setCanFloat(true);
    }

    /** Routes a player can walk, jump, climb, swim, dig and build. */
    @Override
    protected PathNavigation createNavigation(Level level) {
        return new PlayerNavigation(this, level);
    }

    @Nullable
    public ServerPlayer player() {
        return player;
    }

    boolean jumpingNow() {
        return jumping;
    }

    /** The player's own size and pose. */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return player == null ? super.getDimensions(pose) : player.getDimensions(player.getPose());
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
        return player == null ? 1.62F : player.getEyeHeight(player.getPose());
    }

    @Override
    public float maxUpStep() {
        return player == null ? super.maxUpStep() : player.maxUpStep();
    }

    @Override public boolean isInWater() { return player != null ? player.isInWater() : super.isInWater(); }
    @Override public boolean isInLava() { return player != null ? player.isInLava() : super.isInLava(); }
    @Override public boolean isUnderWater() { return player != null ? player.isUnderWater() : super.isUnderWater(); }
    @Override public double getFluidHeight(TagKey<Fluid> tag) { return player != null ? player.getFluidHeight(tag) : super.getFluidHeight(tag); }
    @Override public boolean isAlive() { return player != null && player.isAlive() && !player.isRemoved(); }

    // Whoever hurt the player is who it answers (apoli:retaliate).
    @Override @Nullable public LivingEntity getLastHurtByMob() { return player != null ? player.getLastHurtByMob() : null; }
    @Override public int getLastHurtByMobTimestamp() { return player != null ? player.getLastHurtByMobTimestamp() : 0; }

    @Override
    public boolean isAlliedTo(Entity other) {
        return player != null && (other == player || player.isAlliedTo(other));
    }

    /** Never the player itself, nor anyone they can't hurt; never_target applies as for a mob. */
    @Override
    public boolean canAttack(LivingEntity target) {
        if (player == null || target == player || !target.canBeSeenAsEnemy()) return false;
        if (target instanceof Player other && !player.canHarmPlayer(other)) return false;
        return !MobAiPower.neverTargets(this, target);
    }

    /** As far as the player can reach: three blocks from their eyes to the target's hitbox. */
    public boolean canReach(LivingEntity target) {
        if (player == null) return false;
        net.minecraft.world.phys.AABB box = target.getBoundingBox();
        net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
        double dx = Math.max(Math.max(box.minX - eye.x, eye.x - box.maxX), 0.0D);
        double dy = Math.max(Math.max(box.minY - eye.y, eye.y - box.maxY), 0.0D);
        double dz = Math.max(Math.max(box.minZ - eye.z, eye.z - box.maxZ), 0.0D);
        return dx * dx + dy * dy + dz * dz < 9.0D;
    }

    /** The player swings and hits, as if they had clicked. */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (player == null || !player.isAlive()) return false;
        player.attack(target);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    // Its own swings and sounds would go nowhere: it isn't in the world.
    @Override public void swing(InteractionHand hand) {}
    @Override public void playAmbientSound() {}
}
