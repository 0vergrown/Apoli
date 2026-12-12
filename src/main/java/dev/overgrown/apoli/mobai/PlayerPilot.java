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

public final class PlayerPilot extends PathfinderMob {
    public static final EntityType<PlayerPilot> TYPE = EntityType.Builder.<PlayerPilot>of(PlayerPilot::new, MobCategory.MISC)
        .sized(0.6F, 1.8F).eyeHeight(1.62F).noSummon().noSave().clientTrackingRange(0).build("apoli:player_pilot");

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

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return player == null ? super.getDefaultDimensions(pose) : player.getDimensions(player.getPose());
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

    @Override @Nullable public LivingEntity getLastHurtByMob() { return player != null ? player.getLastHurtByMob() : null; }
    @Override public int getLastHurtByMobTimestamp() { return player != null ? player.getLastHurtByMobTimestamp() : 0; }

    @Override
    public boolean isAlliedTo(Entity other) {
        return player != null && (other == player || player.isAlliedTo(other));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (player == null || target == player || !target.canBeSeenAsEnemy()) return false;
        if (target instanceof Player other && !player.canHarmPlayer(other)) return false;
        return !MobAiPower.neverTargets(this, target);
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return player != null && player.canInteractWithEntity(target, 0.0D);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (player == null || !player.isAlive()) return false;
        player.attack(target);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    @Override public void swing(InteractionHand hand) {}
    @Override public void playAmbientSound() {}
}
