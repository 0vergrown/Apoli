package dev.overgrown.apoli.enchantment.loot;

import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.brewing.EffectInstanceTest;
import dev.overgrown.apoli.brewing.EffectsPredicate;
import dev.overgrown.apoli.data.SlotStacks;
import dev.overgrown.apoli.enchantment.Backports;
import dev.overgrown.apoli.enchantment.IdSet;
import dev.overgrown.apoli.mixin.enchantment.EntityMovementPosInvoker;
import net.minecraft.advancements.critereon.EntitySubPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.NbtPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record ModernEntityPredicate(Optional<IdSet<EntityType<?>>> type, Optional<Distance> distance, Optional<Movement> movement,
                                    Optional<ModernLocationPredicate> location, Optional<ModernLocationPredicate> steppingOn,
                                    Optional<ModernLocationPredicate> movementAffectedBy, Optional<EffectsPredicate> effects,
                                    Optional<CompoundTag> nbt, Optional<Flags> flags, Optional<Equipment> equipment,
                                    Optional<TypeSpecific> typeSpecific, Optional<Integer> periodicTick,
                                    Optional<ModernEntityPredicate> vehicle, Optional<ModernEntityPredicate> passenger,
                                    Optional<ModernEntityPredicate> targetedEntity, Optional<String> team,
                                    Optional<Map<SlotRanges.SlotRange, ModernItemPredicate>> slots) {
    public static final Codec<ModernEntityPredicate> LAZY = ExtraCodecs.lazyInitializedCodec(() -> ModernEntityPredicate.CODEC);

    private record Head(Optional<IdSet<EntityType<?>>> type, Optional<Distance> distance, Optional<Movement> movement,
                        Optional<ModernLocationPredicate> location, Optional<ModernLocationPredicate> steppingOn,
                        Optional<ModernLocationPredicate> movementAffectedBy, Optional<EffectsPredicate> effects,
                        Optional<CompoundTag> nbt, Optional<Flags> flags) {}

    private record Tail(Optional<Equipment> equipment, Optional<TypeSpecific> typeSpecific, Optional<Integer> periodicTick,
                        Optional<ModernEntityPredicate> vehicle, Optional<ModernEntityPredicate> passenger,
                        Optional<ModernEntityPredicate> targetedEntity, Optional<String> team,
                        Optional<Map<SlotRanges.SlotRange, ModernItemPredicate>> slots) {}

    private static final MapCodec<Head> HEAD = RecordCodecBuilder.mapCodec(i -> i.group(
        LoggedOptionalField.strict("type", IdSet.codec(Registries.ENTITY_TYPE)).forGetter(Head::type),
        LoggedOptionalField.strict("distance", Distance.CODEC).forGetter(Head::distance),
        LoggedOptionalField.strict("movement", Movement.CODEC).forGetter(Head::movement),
        LoggedOptionalField.strict("location", ModernLocationPredicate.CODEC).forGetter(Head::location),
        LoggedOptionalField.strict("stepping_on", ModernLocationPredicate.CODEC).forGetter(Head::steppingOn),
        LoggedOptionalField.strict("movement_affected_by", ModernLocationPredicate.CODEC).forGetter(Head::movementAffectedBy),
        LoggedOptionalField.strict("effects", EffectsPredicate.CODEC).forGetter(Head::effects),
        LoggedOptionalField.strict("nbt", ModernCodecs.SNBT).forGetter(Head::nbt),
        LoggedOptionalField.strict("flags", Flags.CODEC).forGetter(Head::flags)
    ).apply(i, Head::new));

    private static final MapCodec<Tail> TAIL = RecordCodecBuilder.mapCodec(i -> i.group(
        LoggedOptionalField.strict("equipment", Equipment.CODEC).forGetter(Tail::equipment),
        LoggedOptionalField.strict("type_specific", TypeSpecific.CODEC).forGetter(Tail::typeSpecific),
        LoggedOptionalField.strict("periodic_tick", ExtraCodecs.POSITIVE_INT).forGetter(Tail::periodicTick),
        LoggedOptionalField.strict("vehicle", LAZY).forGetter(Tail::vehicle),
        LoggedOptionalField.strict("passenger", LAZY).forGetter(Tail::passenger),
        LoggedOptionalField.strict("targeted_entity", LAZY).forGetter(Tail::targetedEntity),
        LoggedOptionalField.strict("team", Codec.STRING).forGetter(Tail::team),
        LoggedOptionalField.strict("slots", Codec.unboundedMap(SlotRanges.CODEC, ModernItemPredicate.lazy())).forGetter(Tail::slots)
    ).apply(i, Tail::new));

    public static final Codec<ModernEntityPredicate> CODEC = Codec.mapPair(HEAD, TAIL).xmap(
        pair -> {
            Head h = pair.getFirst();
            Tail t = pair.getSecond();
            return new ModernEntityPredicate(h.type, h.distance, h.movement, h.location, h.steppingOn, h.movementAffectedBy, h.effects,
                h.nbt, h.flags, t.equipment, t.typeSpecific, t.periodicTick, t.vehicle, t.passenger, t.targetedEntity, t.team, t.slots);
        },
        p -> com.mojang.datafixers.util.Pair.of(
            new Head(p.type, p.distance, p.movement, p.location, p.steppingOn, p.movementAffectedBy, p.effects, p.nbt, p.flags),
            new Tail(p.equipment, p.typeSpecific, p.periodicTick, p.vehicle, p.passenger, p.targetedEntity, p.team, p.slots))
    ).codec();

    private static final Map<ResourceLocation, MobType> MOB_TYPE_TAGS = Map.of(
        new ResourceLocation("undead"), MobType.UNDEAD,
        new ResourceLocation("sensitive_to_smite"), MobType.UNDEAD,
        new ResourceLocation("arthropod"), MobType.ARTHROPOD,
        new ResourceLocation("sensitive_to_bane_of_arthropods"), MobType.ARTHROPOD,
        new ResourceLocation("aquatic"), MobType.WATER,
        new ResourceLocation("sensitive_to_impaling"), MobType.WATER,
        new ResourceLocation("illager"), MobType.ILLAGER);

    private static boolean typeMatches(IdSet<EntityType<?>> set, Entity entity) {
        if (set.contains(entity.getType().builtInRegistryHolder())) return true;
        if (!(entity instanceof LivingEntity living)) return false;
        Optional<TagKey<EntityType<?>>> tag = set.tagKey();
        if (tag.isEmpty()) return false;
        MobType bridged = MOB_TYPE_TAGS.get(tag.get().location());
        return bridged != null && living.getMobType() == bridged;
    }

    public boolean matches(ServerLevel level, @Nullable Vec3 position, @Nullable Entity entity) {
        if (entity == null) return false;
        if (type.isPresent() && !typeMatches(type.get(), entity)) return false;
        if (position == null) {
            if (distance.isPresent()) return false;
        } else if (distance.isPresent() && !distance.get().matches(position.x, position.y, position.z, entity.getX(), entity.getY(), entity.getZ())) {
            return false;
        }
        if (movement.isPresent()) {
            Vec3 perSecond = Backports.knownMovement(entity).scale(20.0);
            if (!movement.get().matches(perSecond.x, perSecond.y, perSecond.z, entity.fallDistance)) return false;
        }
        if (location.isPresent() && !location.get().matches(level, entity.getX(), entity.getY(), entity.getZ())) return false;
        if (steppingOn.isPresent()) {
            Vec3 on = Vec3.atCenterOf(entity.getOnPos());
            if (!steppingOn.get().matches(level, on.x, on.y, on.z)) return false;
        }
        if (movementAffectedBy.isPresent()) {
            Vec3 below = Vec3.atCenterOf(((EntityMovementPosInvoker) entity).apoli$getBlockPosBelowThatAffectsMyMovement());
            if (!movementAffectedBy.get().matches(level, below.x, below.y, below.z)) return false;
        }
        if (effects.isPresent() && !matchesEffects(effects.get(), entity)) return false;
        if (flags.isPresent() && !flags.get().matches(entity)) return false;
        if (equipment.isPresent() && !equipment.get().matches(entity)) return false;
        if (typeSpecific.isPresent() && !typeSpecific.get().matches(entity, level, position)) return false;
        if (vehicle.isPresent() && !vehicle.get().matches(level, position, entity.getVehicle())) return false;
        if (passenger.isPresent()) {
            boolean any = false;
            for (Entity rider : entity.getPassengers()) {
                if (passenger.get().matches(level, position, rider)) {
                    any = true;
                    break;
                }
            }
            if (!any) return false;
        }
        if (targetedEntity.isPresent() && !targetedEntity.get().matches(level, position, entity instanceof Mob mob ? mob.getTarget() : null)) return false;
        if (periodicTick.isPresent() && entity.tickCount % periodicTick.get() != 0) return false;
        if (team.isPresent()) {
            Team found = entity.getTeam();
            if (found == null || !team.get().equals(found.getName())) return false;
        }
        if (slots.isPresent() && !matchesSlots(slots.get(), entity)) return false;
        return nbt.isEmpty() || new NbtPredicate(nbt.get()).matches(entity);
    }

    private static boolean matchesEffects(EffectsPredicate predicate, Entity entity) {
        if (!(entity instanceof LivingEntity living)) return false;
        for (Map.Entry<ResourceLocation, EffectInstanceTest> entry : predicate.effectMap().entrySet()) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(entry.getKey());
            MobEffectInstance instance = effect == null ? null : living.getEffect(effect);
            if (instance == null || !entry.getValue().test(instance)) return false;
        }
        return true;
    }

    private static boolean matchesSlots(Map<SlotRanges.SlotRange, ModernItemPredicate> slots, Entity entity) {
        for (Map.Entry<SlotRanges.SlotRange, ModernItemPredicate> entry : slots.entrySet()) {
            boolean any = false;
            for (int index : entry.getKey().slots()) {
                if (entry.getValue().test(slotStack(entity, index))) {
                    any = true;
                    break;
                }
            }
            if (!any) return false;
        }
        return true;
    }

    private static ItemStack slotStack(Entity entity, int index) {
        if (entity instanceof Player player && SlotStacks.isPlayerSlot(index)) return SlotStacks.playerSlotStack(player, index);
        return entity.getSlot(index).get();
    }

    public record Distance(MinMaxBounds.Doubles x, MinMaxBounds.Doubles y, MinMaxBounds.Doubles z,
                           MinMaxBounds.Doubles horizontal, MinMaxBounds.Doubles absolute) {
        public static final Codec<Distance> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("x", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Distance::x),
            LoggedOptionalField.strict("y", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Distance::y),
            LoggedOptionalField.strict("z", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Distance::z),
            LoggedOptionalField.strict("horizontal", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Distance::horizontal),
            LoggedOptionalField.strict("absolute", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Distance::absolute)
        ).apply(i, Distance::new));

        public boolean matches(double x1, double y1, double z1, double x2, double y2, double z2) {
            float dx = (float) (x1 - x2);
            float dy = (float) (y1 - y2);
            float dz = (float) (z1 - z2);
            if (!x.matches(Mth.abs(dx)) || !y.matches(Mth.abs(dy)) || !z.matches(Mth.abs(dz))) return false;
            return horizontal.matchesSqr(dx * dx + dz * dz) && absolute.matchesSqr(dx * dx + dy * dy + dz * dz);
        }
    }

    public record Movement(MinMaxBounds.Doubles x, MinMaxBounds.Doubles y, MinMaxBounds.Doubles z, MinMaxBounds.Doubles speed,
                           MinMaxBounds.Doubles horizontalSpeed, MinMaxBounds.Doubles verticalSpeed, MinMaxBounds.Doubles fallDistance) {
        public static final Codec<Movement> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("x", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::x),
            LoggedOptionalField.strict("y", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::y),
            LoggedOptionalField.strict("z", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::z),
            LoggedOptionalField.strict("speed", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::speed),
            LoggedOptionalField.strict("horizontal_speed", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::horizontalSpeed),
            LoggedOptionalField.strict("vertical_speed", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::verticalSpeed),
            LoggedOptionalField.strict("fall_distance", ModernCodecs.DOUBLES, MinMaxBounds.Doubles.ANY).forGetter(Movement::fallDistance)
        ).apply(i, Movement::new));

        public boolean matches(double mx, double my, double mz, double fall) {
            if (!x.matches(mx) || !y.matches(my) || !z.matches(mz)) return false;
            if (!speed.matchesSqr(mx * mx + my * my + mz * mz)) return false;
            if (!horizontalSpeed.matchesSqr(mx * mx + mz * mz)) return false;
            if (!verticalSpeed.matches(Math.abs(my))) return false;
            return fallDistance.matches(fall);
        }
    }

    public record Flags(Optional<Boolean> isOnGround, Optional<Boolean> isOnFire, Optional<Boolean> isCrouching,
                        Optional<Boolean> isSprinting, Optional<Boolean> isSwimming, Optional<Boolean> isFlying, Optional<Boolean> isBaby) {
        public static final Codec<Flags> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("is_on_ground", Codec.BOOL).forGetter(Flags::isOnGround),
            LoggedOptionalField.strict("is_on_fire", Codec.BOOL).forGetter(Flags::isOnFire),
            LoggedOptionalField.strict("is_sneaking", Codec.BOOL).forGetter(Flags::isCrouching),
            LoggedOptionalField.strict("is_sprinting", Codec.BOOL).forGetter(Flags::isSprinting),
            LoggedOptionalField.strict("is_swimming", Codec.BOOL).forGetter(Flags::isSwimming),
            LoggedOptionalField.strict("is_flying", Codec.BOOL).forGetter(Flags::isFlying),
            LoggedOptionalField.strict("is_baby", Codec.BOOL).forGetter(Flags::isBaby)
        ).apply(i, Flags::new));

        public boolean matches(Entity entity) {
            if (isOnGround.isPresent() && isOnGround.get() != entity.onGround()) return false;
            if (isOnFire.isPresent() && isOnFire.get() != entity.isOnFire()) return false;
            if (isCrouching.isPresent() && isCrouching.get() != entity.isCrouching()) return false;
            if (isSprinting.isPresent() && isSprinting.get() != entity.isSprinting()) return false;
            if (isSwimming.isPresent() && isSwimming.get() != entity.isSwimming()) return false;
            if (isFlying.isPresent()) {
                boolean flying = entity instanceof LivingEntity living
                    && (living.isFallFlying() || living instanceof Player player && player.getAbilities().flying);
                if (flying != isFlying.get()) return false;
            }
            return isBaby.isEmpty() || !(entity instanceof LivingEntity living) || living.isBaby() == isBaby.get();
        }
    }

    public record Equipment(Optional<ModernItemPredicate> head, Optional<ModernItemPredicate> chest, Optional<ModernItemPredicate> legs,
                            Optional<ModernItemPredicate> feet, Optional<ModernItemPredicate> body, Optional<ModernItemPredicate> mainhand,
                            Optional<ModernItemPredicate> offhand) {
        public static final Codec<Equipment> CODEC = RecordCodecBuilder.create(i -> i.group(
            LoggedOptionalField.strict("head", ModernItemPredicate.lazy()).forGetter(Equipment::head),
            LoggedOptionalField.strict("chest", ModernItemPredicate.lazy()).forGetter(Equipment::chest),
            LoggedOptionalField.strict("legs", ModernItemPredicate.lazy()).forGetter(Equipment::legs),
            LoggedOptionalField.strict("feet", ModernItemPredicate.lazy()).forGetter(Equipment::feet),
            LoggedOptionalField.strict("body", ModernItemPredicate.lazy()).forGetter(Equipment::body),
            LoggedOptionalField.strict("mainhand", ModernItemPredicate.lazy()).forGetter(Equipment::mainhand),
            LoggedOptionalField.strict("offhand", ModernItemPredicate.lazy()).forGetter(Equipment::offhand)
        ).apply(i, Equipment::new));

        public boolean matches(Entity entity) {
            if (!(entity instanceof LivingEntity living)) return false;
            if (head.isPresent() && !head.get().test(living.getItemBySlot(EquipmentSlot.HEAD))) return false;
            if (chest.isPresent() && !chest.get().test(living.getItemBySlot(EquipmentSlot.CHEST))) return false;
            if (legs.isPresent() && !legs.get().test(living.getItemBySlot(EquipmentSlot.LEGS))) return false;
            if (feet.isPresent() && !feet.get().test(living.getItemBySlot(EquipmentSlot.FEET))) return false;
            if (body.isPresent() && !body.get().test(living instanceof AbstractHorse horse ? horse.getSlot(401).get() : ItemStack.EMPTY)) return false;
            if (mainhand.isPresent() && !mainhand.get().test(living.getItemBySlot(EquipmentSlot.MAINHAND))) return false;
            return offhand.isEmpty() || offhand.get().test(living.getItemBySlot(EquipmentSlot.OFFHAND));
        }
    }

    public record TypeSpecific(JsonElement source, @Nullable EntitySubPredicate vanilla, @Nullable List<GameType> gameModes,
                               @Nullable Raid raid) {
        public static final Codec<TypeSpecific> CODEC = ExtraCodecs.JSON.comapFlatMap(TypeSpecific::parse, TypeSpecific::source);

        private record Raid(boolean hasRaid, boolean isCaptain) {}

        private static DataResult<TypeSpecific> parse(JsonElement json) {
            if (!json.isJsonObject()) return DataResult.error(() -> "Expected a type_specific object");
            JsonObject object = json.getAsJsonObject().deepCopy();
            if (!object.has("type")) return DataResult.error(() -> "Missing type_specific type");
            ResourceLocation type = ResourceLocation.tryParse(object.get("type").getAsString());
            if (type == null || !type.getNamespace().equals("minecraft")) return DataResult.error(() -> "Unknown entity sub-predicate: " + object.get("type"));
            if (type.getPath().equals("raider")) {
                boolean hasRaid = object.has("has_raid") && object.get("has_raid").getAsBoolean();
                boolean isCaptain = object.has("is_captain") && object.get("is_captain").getAsBoolean();
                return DataResult.success(new TypeSpecific(json, null, null, new Raid(hasRaid, isCaptain)));
            }
            object.addProperty("type", type.getPath());
            List<GameType> modes = null;
            if (type.getPath().equals("player") && object.has("gamemode") && object.get("gamemode").isJsonArray()) {
                JsonArray array = object.remove("gamemode").getAsJsonArray();
                modes = new ArrayList<>();
                for (JsonElement mode : array) {
                    GameType gameType = GameType.byName(mode.getAsString(), null);
                    if (gameType == null) return DataResult.error(() -> "Unknown game mode: " + mode);
                    modes.add(gameType);
                }
            }
            try {
                List<GameType> found = modes;
                return DataResult.success(new TypeSpecific(json, EntitySubPredicate.fromJson(object), found, null));
            } catch (RuntimeException e) {
                return DataResult.error(() -> "Not a valid type_specific predicate: " + e.getMessage());
            }
        }

        private static boolean isCaptain(Raider raider) {
            ItemStack head = raider.getItemBySlot(EquipmentSlot.HEAD);
            return !head.isEmpty() && ItemStack.matches(head, net.minecraft.world.entity.raid.Raid.getLeaderBannerInstance()) && raider.isPatrolLeader();
        }

        public boolean matches(Entity entity, ServerLevel level, @Nullable Vec3 position) {
            if (raid != null) {
                if (!(entity instanceof Raider raider)) return false;
                boolean inRaid = raider.getCurrentRaid() != null || level.getRaidAt(raider.blockPosition()) != null;
                return inRaid == raid.hasRaid() && isCaptain(raider) == raid.isCaptain();
            }
            if (gameModes != null) {
                if (!(entity instanceof net.minecraft.server.level.ServerPlayer player) || !gameModes.contains(player.gameMode.getGameModeForPlayer())) return false;
            }
            return vanilla == null || vanilla.matches(entity, level, position);
        }
    }
}
