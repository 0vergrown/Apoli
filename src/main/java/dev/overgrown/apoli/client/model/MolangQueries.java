package dev.overgrown.apoli.client.model;

import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.expr.ExprNode;
import dev.overgrown.apoli.data.expr.ExprNodes;
import dev.overgrown.apoli.data.expr.ExprParseException;
import dev.overgrown.apoli.data.expr.ExprVar;
import dev.overgrown.apoli.data.expr.MolangParser;
import dev.overgrown.apoli.util.KnownMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PowerableMob;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

final class MolangQueries implements MolangParser.Queries {
    private static final String PREFIX = "query.";
    private static final String APOLI = "query.apoli";
    private static final double MOVING = 1.0E-3;
    private static final int NO_DIRECTION = 6;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<String, ExprNode> KNOWN = new HashMap<>(128);

    private final Set<String> unknown = new TreeSet<>();

    static {
        put("anim_time", (e, c, l, v) -> v);
        put("frame_alpha", (e, c, l, v) -> partialTick());
        put("controller_speed", (e, c, l, v) -> 1.0);
        put("is_first_person", (e, c, l, v) -> Minecraft.getInstance().options.getCameraType().isFirstPerson() ? 1.0 : 0.0);

        world("actor_count", level -> level instanceof ClientLevel client ? client.getEntityCount() : 0);
        world("day", level -> level.getGameTime() / 24000.0);
        world("moon_brightness", Level::getMoonBrightness);
        world("moon_phase", Level::getMoonPhase);
        world("time_of_day", level -> (level.getDayTime() % 24000L) / 24000.0);
        world("time_stamp", Level::getGameTime);

        entity("life_time", e -> (e.tickCount + partialTick()) / 20.0);
        entity("body_x_rotation", e -> e instanceof LivingEntity ? 0.0 : e.getViewXRot(partialTick()));
        entity("body_y_rotation", MolangQueries::bodyYaw);
        entity("cardinal_facing", e -> e.getDirection().get3DDataValue());
        entity("cardinal_facing_2d", e -> facing2d(e.getDirection()));
        entity("cardinal_player_facing", e -> Minecraft.getInstance().player == null
            ? 0.0 : Minecraft.getInstance().player.getDirection().ordinal());
        entity("distance_from_camera", e -> Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(e.position()));
        entity("get_actor_info_id", Entity::getId);
        entity("ground_speed", e -> Math.hypot(motion(e, Direction.Axis.X), motion(e, Direction.Axis.Z)));
        entity("vertical_speed", e -> motion(e, Direction.Axis.Y));
        entity("yaw_speed", e -> e.getYRot() - e.yRotO);
        entity("movement_direction", MolangQueries::movementDirection);
        entity("rider_body_x_rotation", e -> rider(e, r -> r instanceof LivingEntity ? 0.0 : r.getViewXRot(partialTick())));
        entity("rider_body_y_rotation", e -> rider(e, MolangQueries::bodyYaw));
        entity("rider_head_x_rotation", e -> rider(e, r -> r.getViewXRot(partialTick())));
        entity("rider_head_y_rotation", e -> rider(e, r -> r.getViewYRot(partialTick())));

        is("has_collision", e -> !e.noPhysics);
        is("has_gravity", e -> !e.isNoGravity());
        is("has_owner", e -> e instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
        is("has_player_rider", e -> e.getFirstPassenger() instanceof Player);
        is("has_rider", Entity::isVehicle);
        is("has_cape", e -> e instanceof AbstractClientPlayer player && player.getSkin().capeTexture() != null);
        is("is_alive", Entity::isAlive);
        is("is_angry", e -> e instanceof NeutralMob neutral && neutral.isAngry());
        is("is_breathing", e -> e.getAirSupply() >= e.getMaxAirSupply());
        is("is_fire_immune", e -> e.getType().fireImmune());
        is("is_invisible", Entity::isInvisible);
        is("is_in_contact_with_water", Entity::isInWaterRainOrBubble);
        is("is_in_lava", Entity::isInLava);
        is("is_in_water", Entity::isInWater);
        is("is_in_water_or_rain", Entity::isInWaterOrRain);
        is("is_leashed", e -> e instanceof Leashable leashable && leashable.isLeashed());
        is("is_moving", MolangQueries::moving);
        is("is_on_fire", Entity::isOnFire);
        is("is_on_ground", Entity::onGround);
        is("is_powered", e -> e instanceof PowerableMob powerable && powerable.isPowered());
        is("is_riding", Entity::isPassenger);
        is("is_saddled", e -> e instanceof Saddleable saddleable && saddleable.isSaddled());
        is("is_silent", Entity::isSilent);
        is("is_sneaking", Entity::isCrouching);
        is("is_sprinting", Entity::isSprinting);
        is("is_swimming", Entity::isSwimming);

        living("death_ticks", e -> e.deathTime == 0 ? 0.0 : e.deathTime + partialTick());
        living("equipment_count", MolangQueries::armorPieces);
        living("head_x_rotation", e -> e.getViewXRot(partialTick()));
        living("head_y_rotation", e -> e.getViewYRot(partialTick()));
        living("target_x_rotation", e -> e.getViewXRot(partialTick()));
        living("target_y_rotation", e -> Mth.wrapDegrees(e.getViewYRot(partialTick()) - bodyYaw(e)));
        living("health", LivingEntity::getHealth);
        living("max_health", LivingEntity::getMaxHealth);
        living("hurt_time", e -> e.hurtTime == 0 ? 0.0 : e.hurtTime - partialTick());
        living("invulnerable_ticks", e -> e.invulnerableTime == 0 ? 0.0 : e.invulnerableTime - partialTick());
        living("modified_distance_moved", e -> e.walkAnimation.position(partialTick()));
        living("modified_move_speed", e -> Math.min(1.0F, e.walkAnimation.speed(partialTick())));
        living("scale", LivingEntity::getScale);
        living("sleep_rotation", e -> e.getBedOrientation() == null ? 0.0 : e.getBedOrientation().toYRot());
        living("player_level", e -> e instanceof Player player ? player.experienceLevel : 0.0);
        living("main_hand_item_max_duration", e -> e.getMainHandItem().getUseDuration(e));
        living("main_hand_item_use_duration", e -> e.isUsingItem() && e.getUsedItemHand() == InteractionHand.MAIN_HAND
            ? (e.getTicksUsingItem() + partialTick()) / 20.0 : 0.0);
        living("item_max_use_duration", e -> e.getMainHandItem().getUseDuration(e));
        living("max_durability", e -> e.getMainHandItem().getMaxDamage());
        living("remaining_durability", e -> {
            ItemStack stack = e.getMainHandItem();
            return stack.isDamageableItem() ? stack.getMaxDamage() - stack.getDamageValue() : 1.0;
        });
        living("blocking", e -> e.isBlocking() ? 1.0 : 0.0);
        living("has_head_gear", e -> e.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ? 0.0 : 1.0);
        living("is_baby", e -> e.isBaby() ? 1.0 : 0.0);
        living("is_enchanted", e -> e.getMainHandItem().isEnchanted() ? 1.0 : 0.0);
        living("is_gliding", e -> e.isFallFlying() ? 1.0 : 0.0);
        living("is_sleeping", e -> e.isSleeping() ? 1.0 : 0.0);
        living("is_stackable", e -> e.getMainHandItem().isStackable() ? 1.0 : 0.0);
        living("is_using_item", e -> e.isUsingItem() ? 1.0 : 0.0);
        living("is_wall_climbing", e -> e.onClimbable() ? 1.0 : 0.0);

        navigation("can_climb", path -> path instanceof WallClimberNavigation);
        navigation("can_fly", path -> path instanceof FlyingPathNavigation);
        navigation("can_swim", path -> path instanceof WaterBoundPathNavigation || path instanceof AmphibiousPathNavigation);
        navigation("can_walk", path -> path instanceof GroundPathNavigation || path instanceof AmphibiousPathNavigation);
    }

    @Override
    @Nullable
    public ExprNode find(String name, @Nullable String argument) throws ExprParseException {
        if (name.equals(APOLI)) {
            if (argument == null) {
                throw new ExprParseException("query.apoli needs an Apoli expression in single quotes, such as query.apoli('example:charge')", 0);
            }
            try {
                Expression expression = Expression.of(argument);
                return new ExprNodes.Var((e, c, l, v) -> expression.eval(e, v));
            } catch (IllegalArgumentException e) {
                throw new ExprParseException("query.apoli can't be read: " + e.getMessage(), 0);
            }
        }
        ExprNode known = name.startsWith(PREFIX) ? KNOWN.get(name.substring(PREFIX.length())) : null;
        if (known == null) this.unknown.add(name);
        return known;
    }

    Set<String> unknown() {
        return this.unknown;
    }

    private static void put(String name, ExprVar read) {
        KNOWN.put(name, new ExprNodes.Var(read));
    }

    private static void world(String name, ToDoubleFunction<Level> read) {
        put(name, (e, c, l, v) -> l == null ? 0.0 : read.applyAsDouble(l));
    }

    private static void entity(String name, ToDoubleFunction<Entity> read) {
        put(name, (e, c, l, v) -> e == null ? 0.0 : read.applyAsDouble(e));
    }

    private static void is(String name, Predicate<Entity> test) {
        put(name, (e, c, l, v) -> e != null && test.test(e) ? 1.0 : 0.0);
    }

    private static void living(String name, ToDoubleFunction<LivingEntity> read) {
        put(name, (e, c, l, v) -> e instanceof LivingEntity living ? read.applyAsDouble(living) : 0.0);
    }

    private static void navigation(String name, Predicate<PathNavigation> test) {
        put(name, (e, c, l, v) -> e instanceof Mob mob && !mob.isNoAi() && test.test(mob.getNavigation()) ? 1.0 : 0.0);
    }

    private static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    private static double motion(Entity entity, Direction.Axis axis) {
        return KnownMotion.observed(entity, axis);
    }

    private static boolean moving(Entity entity) {
        return Math.abs(motion(entity, Direction.Axis.X)) + Math.abs(motion(entity, Direction.Axis.Z)) > MOVING;
    }

    private static double movementDirection(Entity entity) {
        return moving(entity)
            ? Direction.getNearest(motion(entity, Direction.Axis.X), motion(entity, Direction.Axis.Y), motion(entity, Direction.Axis.Z)).get3DDataValue()
            : NO_DIRECTION;
    }

    private static double facing2d(Direction direction) {
        return direction.getAxis() == Direction.Axis.Y ? NO_DIRECTION : direction.get3DDataValue();
    }

    private static double bodyYaw(Entity entity) {
        return entity instanceof LivingEntity living
            ? Mth.rotLerp(partialTick(), living.yBodyRotO, living.yBodyRot)
            : entity.getViewYRot(partialTick());
    }

    private static double rider(Entity entity, ToDoubleFunction<Entity> read) {
        Entity rider = entity.getFirstPassenger();
        return rider == null ? 0.0 : read.applyAsDouble(rider);
    }

    private static double armorPieces(LivingEntity entity) {
        int worn = 0;
        for (EquipmentSlot slot : ARMOR) {
            if (!entity.getItemBySlot(slot).isEmpty()) worn++;
        }
        return worn;
    }
}
