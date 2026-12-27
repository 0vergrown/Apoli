package dev.overgrown.apoli.attribute;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.compat.forge.ForgeRegistryWrapper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public final class ApoliAttributes {
    private ApoliAttributes() {}

    public static final double DEFAULT_BLOCK_INTERACTION_RANGE = 4.5;
    public static final double DEFAULT_ENTITY_INTERACTION_RANGE = 3.0;

    public static final ResourceLocation BLOCK_INTERACTION_RANGE_ID = Apoli.id("player.block_interaction_range");
    public static final ResourceLocation ENTITY_INTERACTION_RANGE_ID = Apoli.id("player.entity_interaction_range");

    public static final Attribute BLOCK_INTERACTION_RANGE = new RangedAttribute(
        "attribute.name.player.block_interaction_range", DEFAULT_BLOCK_INTERACTION_RANGE, 0.0, 64.0).setSyncable(true);

    public static final Attribute ENTITY_INTERACTION_RANGE = new RangedAttribute(
        "attribute.name.player.entity_interaction_range", DEFAULT_ENTITY_INTERACTION_RANGE, 0.0, 64.0).setSyncable(true);

    public static final ResourceLocation BURNING_TIME_ID = Apoli.id("generic.burning_time");
    public static final ResourceLocation EXPLOSION_KNOCKBACK_RESISTANCE_ID = Apoli.id("generic.explosion_knockback_resistance");
    public static final ResourceLocation MOVEMENT_EFFICIENCY_ID = Apoli.id("generic.movement_efficiency");
    public static final ResourceLocation OXYGEN_BONUS_ID = Apoli.id("generic.oxygen_bonus");
    public static final ResourceLocation WATER_MOVEMENT_EFFICIENCY_ID = Apoli.id("generic.water_movement_efficiency");
    public static final ResourceLocation MINING_EFFICIENCY_ID = Apoli.id("player.mining_efficiency");
    public static final ResourceLocation SNEAKING_SPEED_ID = Apoli.id("player.sneaking_speed");
    public static final ResourceLocation SUBMERGED_MINING_SPEED_ID = Apoli.id("player.submerged_mining_speed");
    public static final ResourceLocation SWEEPING_DAMAGE_RATIO_ID = Apoli.id("player.sweeping_damage_ratio");

    public static final Attribute BURNING_TIME = new RangedAttribute(
        "attribute.name.generic.burning_time", 1.0, 0.0, 1024.0).setSyncable(true);
    public static final Attribute EXPLOSION_KNOCKBACK_RESISTANCE = new RangedAttribute(
        "attribute.name.generic.explosion_knockback_resistance", 0.0, 0.0, 1.0).setSyncable(true);
    public static final Attribute MOVEMENT_EFFICIENCY = new RangedAttribute(
        "attribute.name.generic.movement_efficiency", 0.0, 0.0, 1.0).setSyncable(true);
    public static final Attribute OXYGEN_BONUS = new RangedAttribute(
        "attribute.name.generic.oxygen_bonus", 0.0, 0.0, 1024.0).setSyncable(true);
    public static final Attribute WATER_MOVEMENT_EFFICIENCY = new RangedAttribute(
        "attribute.name.generic.water_movement_efficiency", 0.0, 0.0, 1.0).setSyncable(true);
    public static final Attribute MINING_EFFICIENCY = new RangedAttribute(
        "attribute.name.player.mining_efficiency", 0.0, 0.0, 1024.0).setSyncable(true);
    public static final Attribute SNEAKING_SPEED = new RangedAttribute(
        "attribute.name.player.sneaking_speed", 0.3, 0.0, 1.0).setSyncable(true);
    public static final Attribute SUBMERGED_MINING_SPEED = new RangedAttribute(
        "attribute.name.player.submerged_mining_speed", 0.2, 0.0, 20.0).setSyncable(true);
    public static final Attribute SWEEPING_DAMAGE_RATIO = new RangedAttribute(
        "attribute.name.player.sweeping_damage_ratio", 0.0, 0.0, 1.0).setSyncable(true);

    private static final Map<ResourceLocation, ResourceLocation> ALIASES = new HashMap<>();

    private static @Nullable Attribute blockRange;
    private static @Nullable Attribute entityRange;

    static {
        alias("minecraft", "player.block_interaction_range", BLOCK_INTERACTION_RANGE_ID);
        alias("minecraft", "player.entity_interaction_range", ENTITY_INTERACTION_RANGE_ID);
        alias("minecraft", "block_interaction_range", BLOCK_INTERACTION_RANGE_ID);
        alias("minecraft", "entity_interaction_range", ENTITY_INTERACTION_RANGE_ID);
        alias("origins", "player.block_interaction_range", BLOCK_INTERACTION_RANGE_ID);
        alias("origins", "player.entity_interaction_range", ENTITY_INTERACTION_RANGE_ID);
        alias("reach-entity-attributes", "reach", BLOCK_INTERACTION_RANGE_ID);
        alias("reach-entity-attributes", "attack_range", ENTITY_INTERACTION_RANGE_ID);
        backport(BURNING_TIME_ID);
        backport(EXPLOSION_KNOCKBACK_RESISTANCE_ID);
        backport(MOVEMENT_EFFICIENCY_ID);
        backport(OXYGEN_BONUS_ID);
        backport(WATER_MOVEMENT_EFFICIENCY_ID);
        backport(MINING_EFFICIENCY_ID);
        backport(SNEAKING_SPEED_ID);
        backport(SUBMERGED_MINING_SPEED_ID);
        backport(SWEEPING_DAMAGE_RATIO_ID);
    }

    private static void backport(ResourceLocation id) {
        String path = id.getPath();
        alias("minecraft", path, id);
        alias("minecraft", path.substring(path.indexOf('.') + 1), id);
    }

    private static void alias(String namespace, String path, ResourceLocation target) {
        ALIASES.put(new ResourceLocation(namespace, path), target);
    }

    public static void register() {
        registerReach(BLOCK_INTERACTION_RANGE_ID, BLOCK_INTERACTION_RANGE, "block_reach");
        registerReach(ENTITY_INTERACTION_RANGE_ID, ENTITY_INTERACTION_RANGE, "entity_reach");
        Registry.register(BuiltInRegistries.ATTRIBUTE, BURNING_TIME_ID, BURNING_TIME);
        Registry.register(BuiltInRegistries.ATTRIBUTE, EXPLOSION_KNOCKBACK_RESISTANCE_ID, EXPLOSION_KNOCKBACK_RESISTANCE);
        Registry.register(BuiltInRegistries.ATTRIBUTE, MOVEMENT_EFFICIENCY_ID, MOVEMENT_EFFICIENCY);
        Registry.register(BuiltInRegistries.ATTRIBUTE, OXYGEN_BONUS_ID, OXYGEN_BONUS);
        Registry.register(BuiltInRegistries.ATTRIBUTE, WATER_MOVEMENT_EFFICIENCY_ID, WATER_MOVEMENT_EFFICIENCY);
        Registry.register(BuiltInRegistries.ATTRIBUTE, MINING_EFFICIENCY_ID, MINING_EFFICIENCY);
        Registry.register(BuiltInRegistries.ATTRIBUTE, SNEAKING_SPEED_ID, SNEAKING_SPEED);
        Registry.register(BuiltInRegistries.ATTRIBUTE, SUBMERGED_MINING_SPEED_ID, SUBMERGED_MINING_SPEED);
        Registry.register(BuiltInRegistries.ATTRIBUTE, SWEEPING_DAMAGE_RATIO_ID, SWEEPING_DAMAGE_RATIO);
    }

    private static void registerReach(ResourceLocation id, Attribute attribute, String forgeName) {
        if (BuiltInRegistries.ATTRIBUTE instanceof ForgeRegistryWrapper wrapper) {
            wrapper.apoli$alias(id, new ResourceLocation("forge", forgeName));
        } else {
            Registry.register(BuiltInRegistries.ATTRIBUTE, id, attribute);
        }
    }

    public static AttributeSupplier.Builder addLiving(AttributeSupplier.Builder builder) {
        return builder.add(BURNING_TIME).add(EXPLOSION_KNOCKBACK_RESISTANCE).add(MOVEMENT_EFFICIENCY).add(OXYGEN_BONUS).add(WATER_MOVEMENT_EFFICIENCY);
    }

    public static AttributeSupplier.Builder addPlayer(AttributeSupplier.Builder builder) {
        return builder.add(MINING_EFFICIENCY).add(SNEAKING_SPEED).add(SUBMERGED_MINING_SPEED).add(SWEEPING_DAMAGE_RATIO);
    }

    public static double value(LivingEntity entity, Attribute attribute) {
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance == null ? attribute.getDefaultValue() : instance.getValue();
    }

    public static ResourceLocation resolve(ResourceLocation id) {
        ResourceLocation aliased = ALIASES.get(id);
        return aliased == null ? id : aliased;
    }

    public static Attribute get(ResourceLocation id) {
        return BuiltInRegistries.ATTRIBUTE.get(resolve(id));
    }

    public static double blockInteractionRange(LivingEntity entity) {
        if (blockRange == null) blockRange = BuiltInRegistries.ATTRIBUTE.get(BLOCK_INTERACTION_RANGE_ID);
        return valueOf(entity, blockRange, DEFAULT_BLOCK_INTERACTION_RANGE);
    }

    public static double entityInteractionRange(LivingEntity entity) {
        if (entityRange == null) entityRange = BuiltInRegistries.ATTRIBUTE.get(ENTITY_INTERACTION_RANGE_ID);
        return valueOf(entity, entityRange, DEFAULT_ENTITY_INTERACTION_RANGE);
    }

    public static double blockInteractionBonus(LivingEntity entity) {
        return blockInteractionRange(entity) - DEFAULT_BLOCK_INTERACTION_RANGE;
    }

    public static double entityInteractionBonus(LivingEntity entity) {
        return entityInteractionRange(entity) - DEFAULT_ENTITY_INTERACTION_RANGE;
    }

    public static double extendSquared(double squaredDistance, double bonus) {
        if (bonus == 0.0) return squaredDistance;
        return Mth.square(Math.max(0.0, Math.sqrt(squaredDistance) + bonus));
    }

    private static double valueOf(LivingEntity entity, @Nullable Attribute attribute, double fallback) {
        if (entity == null || attribute == null) return fallback;
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance == null ? fallback : instance.getValue();
    }
}
