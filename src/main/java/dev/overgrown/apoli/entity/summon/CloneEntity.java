package dev.overgrown.apoli.entity.summon;

import dev.overgrown.apoli.mobai.MobAiPower;
import dev.overgrown.apoli.mobai.ReplaceableAi;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

public class CloneEntity extends Monster implements OwnableEntity, CrossbowAttackMob, Temporary, ReplaceableAi {
    private static final double COMBAT_SPEED = 1.35;
    private static final float SHOOTING_RANGE = 32f;
    private static final int OWN_PRIORITY = 100;

    private static final EntityDataAccessor<Optional<UUID>> OWNER =
        SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> SLIM =
        SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SITTING =
        SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGING =
        SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> WIDE_TEXTURE =
        SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SLIM_TEXTURE =
        SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.STRING);

    private boolean canAttack = true;
    private boolean canSit = true;
    private boolean followOwner = true;
    private int maxLifeTime = 1200;
    private int lifeTicks = 1200;
    @Nullable
    private ResourceLocation summonId;

    public double xCloakO;
    public double yCloakO;
    public double zCloakO;
    public double xCloak;
    public double yCloak;
    public double zCloak;
    public float oBob;
    public float bob;

    private MeleeAttackGoal meleeGoal;
    private RangedBowAttackGoal<CloneEntity> bowGoal;
    private RangedCrossbowAttackGoal<CloneEntity> crossbowGoal;
    private Goal followGoal;
    private Goal lookGoal;
    private Goal lookAroundGoal;
    private Goal defendGoal;
    private Goal fightGoal;
    private Goal revengeGoal;
    private int replacedAi;
    @Nullable
    private Item mainWeapon;
    @Nullable
    private Item offWeapon;

    public CloneEntity(EntityType<? extends CloneEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(false);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.MOVEMENT_SPEED, 0.35)
            .add(Attributes.FOLLOW_RANGE, 64.0)
            .add(Attributes.ATTACK_DAMAGE, 2.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(OWNER, Optional.empty());
        this.entityData.define(SLIM, false);
        this.entityData.define(SITTING, false);
        this.entityData.define(CHARGING, false);
        this.entityData.define(WIDE_TEXTURE, "");
        this.entityData.define(SLIM_TEXTURE, "");
    }

    @Override
    protected void registerGoals() {
        this.meleeGoal = new MeleeAttackGoal(this, COMBAT_SPEED, false);
        this.bowGoal = new RangedBowAttackGoal<>(this, COMBAT_SPEED, 20, SHOOTING_RANGE);
        this.crossbowGoal = new RangedCrossbowAttackGoal<>(this, COMBAT_SPEED, SHOOTING_RANGE);

        this.followGoal = new FollowOwnerGoal(this);
        this.lookGoal = new LookAtPlayerGoal(this, Player.class, 16f);
        this.lookAroundGoal = new RandomLookAroundGoal(this);
        this.defendGoal = new DefendOwnerGoal(this);
        this.fightGoal = new FightForOwnerGoal(this);
        this.revengeGoal = new HurtByTargetGoal(this);

        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.updateOwnGoals();
    }

    @Override
    public void replaceAi(int parts) {
        this.replacedAi = parts;
        this.updateOwnGoals();
    }

    private void updateOwnGoals() {
        boolean acts = (this.replacedAi & ACTIONS) == 0;
        boolean looks = (this.replacedAi & LOOKING) == 0;
        boolean picksTargets = (this.replacedAi & TARGETS) == 0;
        this.updateWeaponGoals(this.getTarget());
        place(this.goalSelector, OWN_PRIORITY + 2, this.followGoal, acts);
        place(this.goalSelector, OWN_PRIORITY + 4, this.lookGoal, looks);
        place(this.goalSelector, OWN_PRIORITY + 6, this.lookAroundGoal, looks);
        place(this.targetSelector, OWN_PRIORITY, this.defendGoal, picksTargets);
        place(this.targetSelector, OWN_PRIORITY + 1, this.fightGoal, picksTargets);
        place(this.targetSelector, OWN_PRIORITY + 2, this.revengeGoal, picksTargets);
    }

    private static void place(GoalSelector selector, int priority, Goal goal, boolean active) {
        if (active) selector.addGoal(priority, goal);
        else selector.removeGoal(goal);
    }

    private void updateWeaponGoals(@Nullable LivingEntity target) {
        boolean acts = (this.replacedAi & ACTIONS) == 0;
        boolean bow = this.isHolding(Items.BOW);
        boolean crossbow = !bow && this.isHolding(is -> is.getItem() instanceof CrossbowItem);
        place(this.goalSelector, OWN_PRIORITY + 1, this.bowGoal, acts && bow);
        place(this.goalSelector, OWN_PRIORITY + 1, this.crossbowGoal, acts && crossbow);
        place(this.goalSelector, OWN_PRIORITY + 1, this.meleeGoal, acts && !bow && !crossbow);
        if (this.getTarget() != null || target == null || !target.isAlive() || this.isSitting()) return;
        if (this.canAttack(target)) this.setTarget(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.setXxa(0.0F);
    }

    @Override
    public void tick() {
        LivingEntity target = this.getTarget();
        super.tick();
        if (this.level().isClientSide) {
            this.moveCloak();
            return;
        }
        if (this.isDeadOrDying()) return;
        Item main = this.getMainHandItem().getItem();
        Item off = this.getOffhandItem().getItem();
        if (main != this.mainWeapon || off != this.offWeapon) {
            this.mainWeapon = main;
            this.offWeapon = off;
            this.updateWeaponGoals(target);
            MobAiPower.removeAgain(this);
        }
        LivingEntity owner = this.getOwner();
        boolean expired = this.maxLifeTime > 0 && --this.lifeTicks <= 0;
        if (owner == null || owner.level() != this.level() || expired) {
            Summons.expire(this);
        }
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.isSitting();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player == this.getOwner() && this.canSit) {
            if (!this.level().isClientSide) {
                this.toggleSitting();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float pullProgress) {
        if (this.isHolding(is -> is.getItem() instanceof CrossbowItem)) {
            this.performCrossbowAttack(this, 1.6f);
            return;
        }
        ItemStack bow = this.getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW));
        ItemStack arrowStack = this.getProjectile(bow);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, arrowStack, pullProgress);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;

        double dx = target.getX() - this.getX();
        double dy = target.getY(0.3333333333333333) - arrow.getY();
        double dz = target.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + horizontal * 0.2, dz, 1.6f, 14 - this.level().getDifficulty().getId() * 4);

        this.playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (this.getRandom().nextFloat() * 0.4f + 1.2f) + pullProgress * 0.5f);
        this.level().addFreshEntity(arrow);
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        this.entityData.set(CHARGING, charging);
    }

    public boolean isCharging() {
        return this.entityData.get(CHARGING);
    }

    @Override
    public void shootCrossbowProjectile(LivingEntity target, net.minecraft.world.item.ItemStack crossbow, net.minecraft.world.entity.projectile.Projectile projectile, float spray) {
        this.shootCrossbowProjectile(this, target, projectile, spray, 1.6f);
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    public boolean canTargetEntity(@Nullable LivingEntity target) {
        LivingEntity owner = this.getOwner();
        if (owner == null || target == null || !this.canAttack || this.isSitting() || target == owner || target == this) return false;
        if (target instanceof OwnableEntity ownable && ownable.getOwner() == owner) return false;
        return this.canAttack(target);
    }

    @Override
    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(OWNER).orElse(null);
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.entityData.set(OWNER, Optional.ofNullable(uuid));
    }

    @Override
    @Nullable
    public LivingEntity getOwner() {
        UUID uuid = this.getOwnerUUID();
        if (uuid == null) return null;
        return this.level().getPlayerByUUID(uuid);
    }

    public void setOwner(@Nullable Player owner) {
        this.setOwnerUUID(owner == null ? null : owner.getUUID());
    }

    public boolean isOwned() {
        return this.entityData.get(OWNER).isPresent();
    }

    public void setSlim(boolean slim) {
        this.entityData.set(SLIM, slim);
    }

    public boolean isSlim() {
        return this.entityData.get(SLIM);
    }

    public boolean isSitting() {
        return this.entityData.get(SITTING);
    }

    public void setSitting(boolean sitting) {
        this.entityData.set(SITTING, sitting);
    }

    public void toggleSitting() {
        this.setSitting(!this.isSitting());
        if (this.isSitting()) {
            this.setTarget(null);
            this.getNavigation().stop();
        }
    }

    public void setWideTexture(@Nullable ResourceLocation texture) {
        this.entityData.set(WIDE_TEXTURE, texture == null ? "" : texture.toString());
    }

    public void setSlimTexture(@Nullable ResourceLocation texture) {
        this.entityData.set(SLIM_TEXTURE, texture == null ? "" : texture.toString());
    }

    @Nullable
    public ResourceLocation getCustomTexture(boolean slim) {

        ResourceLocation wide = parseTexture(this.entityData.get(WIDE_TEXTURE));
        ResourceLocation slimTex = parseTexture(this.entityData.get(SLIM_TEXTURE));
        if (slim) return slimTex != null ? slimTex : wide;
        return wide != null ? wide : slimTex;
    }

    @Nullable
    private static ResourceLocation parseTexture(String raw) {
        return raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
    }

    public void setCanAttack(boolean canAttack) {
        this.canAttack = canAttack;
    }

    public void setCanSit(boolean canSit) {
        this.canSit = canSit;
    }

    public void setFollowOwner(boolean followOwner) {
        this.followOwner = followOwner;
    }

    public void setSummonId(@Nullable ResourceLocation id) {
        this.summonId = id;
    }

    @Override
    @Nullable
    public ResourceLocation getSummonId() {
        return this.summonId;
    }

    @Override
    public void setMaxLifeTime(int ticks) {
        this.maxLifeTime = ticks;
        this.lifeTicks = ticks;
    }

    @Override
    public int getMaxLifeTime() {
        return this.maxLifeTime;
    }

    @Override
    public int getRemainingLifeTime() {
        return this.maxLifeTime > 0 ? this.lifeTicks : -1;
    }

    private void moveCloak() {
        this.xCloakO = this.xCloak;
        this.yCloakO = this.yCloak;
        this.zCloakO = this.zCloak;
        double dx = this.getX() - this.xCloak;
        double dy = this.getY() - this.yCloak;
        double dz = this.getZ() - this.zCloak;
        if (Math.abs(dx) > 10.0) this.xCloakO = this.xCloak = this.getX();
        else this.xCloak += dx * 0.25;
        if (Math.abs(dy) > 10.0) this.yCloakO = this.yCloak = this.getY();
        else this.yCloak += dy * 0.25;
        if (Math.abs(dz) > 10.0) this.zCloakO = this.zCloak = this.getZ();
        else this.zCloak += dz * 0.25;
        this.oBob = this.bob;
        double mx = this.getX() - this.xo;
        double mz = this.getZ() - this.zo;
        float step = this.onGround() && !this.isDeadOrDying() ? (float) Math.min(0.1, Math.sqrt(mx * mx + mz * mz)) : 0.0F;
        this.bob += (step - this.bob) * 0.4F;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        Summons.onRemoved(this);
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.PLAYERS;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID owner = this.getOwnerUUID();
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Slim", this.isSlim());
        tag.putBoolean("Sitting", this.isSitting());
        tag.putString("WideTexture", this.entityData.get(WIDE_TEXTURE));
        tag.putString("SlimTexture", this.entityData.get(SLIM_TEXTURE));
        tag.putBoolean("CanAttack", this.canAttack);
        tag.putBoolean("CanSit", this.canSit);
        tag.putBoolean("FollowOwner", this.followOwner);
        tag.putInt("MaxLifeTime", this.maxLifeTime);
        tag.putInt("LifeTicks", this.lifeTicks);
        if (this.summonId != null) tag.putString("SummonId", this.summonId.toString());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(false);
        if (tag.hasUUID("Owner")) this.setOwnerUUID(tag.getUUID("Owner"));
        this.setSlim(tag.getBoolean("Slim"));
        this.setSitting(tag.getBoolean("Sitting"));
        this.entityData.set(WIDE_TEXTURE, tag.getString("WideTexture"));
        this.entityData.set(SLIM_TEXTURE, tag.getString("SlimTexture"));
        if (tag.contains("CanAttack")) this.canAttack = tag.getBoolean("CanAttack");
        if (tag.contains("CanSit")) this.canSit = tag.getBoolean("CanSit");
        if (tag.contains("FollowOwner")) this.followOwner = tag.getBoolean("FollowOwner");
        if (tag.contains("MaxLifeTime")) this.setMaxLifeTime(tag.getInt("MaxLifeTime"));
        if (tag.contains("LifeTicks")) this.lifeTicks = tag.getInt("LifeTicks");
        if (tag.contains("SummonId")) this.summonId = ResourceLocation.tryParse(tag.getString("SummonId"));
    }

    static class FollowOwnerGoal extends Goal {
        private static final double MAX_DISTANCE = 32;
        private static final double MIN_DISTANCE = 6;
        private final CloneEntity clone;
        private LivingEntity owner;
        private int repathCooldown;

        FollowOwnerGoal(CloneEntity clone) {
            this.clone = clone;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            this.owner = this.clone.getOwner();
            return !this.clone.isSitting() && this.clone.followOwner && this.owner != null
                && this.clone.distanceTo(this.owner) >= MAX_DISTANCE;
        }

        @Override
        public boolean canContinueToUse() {
            return !this.clone.isSitting() && this.owner != null && this.clone.followOwner
                && this.clone.distanceTo(this.owner) >= MIN_DISTANCE;
        }

        @Override
        public void start() {
            this.repathCooldown = 0;
        }

        @Override
        public void stop() {
            this.owner = null;
            this.clone.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.owner == null) return;
            this.clone.getLookControl().setLookAt(this.owner, 10f, this.clone.getMaxHeadXRot());
            if (--this.repathCooldown > 0) return;
            this.repathCooldown = 10;
            this.clone.getNavigation().moveTo(this.owner, COMBAT_SPEED);
        }
    }

    abstract static class OwnerTargetGoal extends TargetGoal {
        protected final CloneEntity clone;
        @Nullable
        protected LivingEntity candidate;
        protected int timestamp;

        OwnerTargetGoal(CloneEntity clone) {
            super(clone, false);
            this.clone = clone;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public void start() {
            this.clone.setTarget(this.candidate);
            super.start();
        }
    }

    static class DefendOwnerGoal extends OwnerTargetGoal {
        DefendOwnerGoal(CloneEntity clone) {
            super(clone);
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.clone.getOwner();
            if (owner == null) return false;
            LivingEntity attacker = owner.getLastHurtByMob();
            int time = owner.getLastHurtByMobTimestamp();
            if (attacker != null && time != this.timestamp && this.clone.canTargetEntity(attacker)) {
                this.candidate = attacker;
                this.timestamp = time;
                return true;
            }
            return false;
        }
    }

    static class FightForOwnerGoal extends OwnerTargetGoal {
        FightForOwnerGoal(CloneEntity clone) {
            super(clone);
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = this.clone.getOwner();
            if (owner == null) return false;
            LivingEntity victim = owner.getLastHurtMob();
            int time = owner.getLastHurtMobTimestamp();
            if (victim != null && time != this.timestamp && this.clone.canTargetEntity(victim)) {
                this.candidate = victim;
                this.timestamp = time;
                return true;
            }
            return false;
        }
    }
}
