package dev.overgrown.apoli.enchantment.effects;

import dev.overgrown.apoli.enchantment.loot.ModernCodecs;
import dev.overgrown.apoli.enchantment.EnchantmentHooks;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.enchantment.Backports;
import dev.overgrown.apoli.enchantment.EnchantedItemInUse;
import dev.overgrown.apoli.enchantment.IdSet;
import dev.overgrown.apoli.enchantment.LevelBasedValue;
import dev.overgrown.apoli.enchantment.TypeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.commands.CommandFunction;
import net.minecraft.resources.RegistryFileCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerFunctionManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.slf4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface EnchantmentEntityEffect extends EnchantmentLocationBasedEffect {
    TypeRegistry<EnchantmentEntityEffect> TYPES = new TypeRegistry<>("enchantment entity effect", EnchantmentEntityEffect::codec);
    Codec<EnchantmentEntityEffect> CODEC = TYPES.codec();
    Codec<EnchantmentEntityEffect> LAZY = ExtraCodecs.lazyInitializedCodec(() -> CODEC);

    Codec<Holder<SoundEvent>> SOUND = SoundEvent.CODEC;
    Codec<Holder<DamageType>> DAMAGE_TYPE = RegistryFileCodec.create(Registries.DAMAGE_TYPE, DamageType.CODEC);
    Codec<GameEvent> GAME_EVENT = BuiltInRegistries.GAME_EVENT.byNameCodec();

    static void bootstrap() {
        TYPES.register(new ResourceLocation("all_of"), AllOf.CODEC);
        TYPES.register(new ResourceLocation("apply_mob_effect"), ApplyMobEffect.CODEC);
        TYPES.register(new ResourceLocation("damage_entity"), DamageEntity.CODEC);
        TYPES.register(new ResourceLocation("damage_item"), DamageItem.CODEC);
        TYPES.register(new ResourceLocation("explode"), Explode.CODEC);
        TYPES.register(new ResourceLocation("ignite"), Ignite.CODEC);
        TYPES.register(new ResourceLocation("play_sound"), PlaySound.CODEC);
        TYPES.register(new ResourceLocation("replace_block"), ReplaceBlock.CODEC);
        TYPES.register(new ResourceLocation("replace_disk"), ReplaceDisk.CODEC);
        TYPES.register(new ResourceLocation("run_function"), RunFunction.CODEC);
        TYPES.register(new ResourceLocation("set_block_properties"), SetBlockProperties.CODEC);
        TYPES.register(new ResourceLocation("spawn_particles"), SpawnParticles.CODEC);
        TYPES.register(new ResourceLocation("summon_entity"), SummonEntity.CODEC);
        TYPES.register(new ResourceLocation("apply_exhaustion"), ApplyExhaustion.CODEC);
        TYPES.register(new ResourceLocation("apply_impulse"), ApplyImpulse.CODEC);
        TYPES.register(new ResourceLocation("change_item_damage"), ChangeItemDamage.CODEC);
    }

    void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position);

    @Override
    default void onChangedBlock(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position, boolean becameActive) {
        apply(level, enchantmentLevel, item, entity, position);
    }

    @Override
    MapCodec<? extends EnchantmentEntityEffect> codec();

    record AllOf(List<EnchantmentEntityEffect> effects) implements EnchantmentEntityEffect {
        public static final MapCodec<AllOf> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LAZY.listOf().fieldOf("effects").forGetter(AllOf::effects)
        ).apply(i, AllOf::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            for (EnchantmentEntityEffect effect : effects) effect.apply(level, enchantmentLevel, item, entity, position);
        }

        @Override
        public MapCodec<AllOf> codec() {
            return CODEC;
        }
    }

    record ApplyMobEffect(IdSet<MobEffect> toApply, LevelBasedValue minDuration, LevelBasedValue maxDuration,
                          LevelBasedValue minAmplifier, LevelBasedValue maxAmplifier) implements EnchantmentEntityEffect {
        public static final MapCodec<ApplyMobEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            IdSet.codec(Registries.MOB_EFFECT).fieldOf("to_apply").forGetter(ApplyMobEffect::toApply),
            LevelBasedValue.CODEC.fieldOf("min_duration").forGetter(ApplyMobEffect::minDuration),
            LevelBasedValue.CODEC.fieldOf("max_duration").forGetter(ApplyMobEffect::maxDuration),
            LevelBasedValue.CODEC.fieldOf("min_amplifier").forGetter(ApplyMobEffect::minAmplifier),
            LevelBasedValue.CODEC.fieldOf("max_amplifier").forGetter(ApplyMobEffect::maxAmplifier)
        ).apply(i, ApplyMobEffect::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            if (!(entity instanceof LivingEntity living)) return;
            RandomSource random = living.getRandom();
            Optional<Holder<MobEffect>> effect = toApply.randomElement(BuiltInRegistries.MOB_EFFECT, random);
            if (effect.isEmpty()) return;
            int duration = Math.round(Mth.randomBetween(random, minDuration.calculate(enchantmentLevel), maxDuration.calculate(enchantmentLevel)) * 20.0F);
            int amplifier = Math.max(0, Math.round(Mth.randomBetween(random, minAmplifier.calculate(enchantmentLevel), maxAmplifier.calculate(enchantmentLevel))));
            living.addEffect(new MobEffectInstance(effect.get().value(), duration, amplifier));
        }

        @Override
        public MapCodec<ApplyMobEffect> codec() {
            return CODEC;
        }
    }

    record DamageEntity(LevelBasedValue minDamage, LevelBasedValue maxDamage, Holder<DamageType> damageType) implements EnchantmentEntityEffect {
        public static final MapCodec<DamageEntity> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("min_damage").forGetter(DamageEntity::minDamage),
            LevelBasedValue.CODEC.fieldOf("max_damage").forGetter(DamageEntity::maxDamage),
            DAMAGE_TYPE.fieldOf("damage_type").forGetter(DamageEntity::damageType)
        ).apply(i, DamageEntity::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            float amount = Mth.randomBetween(EnchantmentHooks.random(entity), minDamage.calculate(enchantmentLevel), maxDamage.calculate(enchantmentLevel));
            entity.hurt(new DamageSource(damageType, item.owner()), amount);
        }

        @Override
        public MapCodec<DamageEntity> codec() {
            return CODEC;
        }
    }

    record DamageItem(LevelBasedValue amount) implements EnchantmentEntityEffect {
        public static final MapCodec<DamageItem> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("amount").forGetter(DamageItem::amount)
        ).apply(i, DamageItem::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            ServerPlayer player = item.owner() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
            Backports.hurtAndBreak(item.itemStack(), (int) amount.calculate(enchantmentLevel), level, player, item.onBreak());
        }

        @Override
        public MapCodec<DamageItem> codec() {
            return CODEC;
        }
    }

    record Explode(boolean attributeToUser, Optional<Holder<DamageType>> damageType, Optional<LevelBasedValue> knockbackMultiplier,
                   Optional<HolderSet<Block>> immuneBlocks, Vec3 offset, LevelBasedValue radius, boolean createFire,
                   Level.ExplosionInteraction blockInteraction, Optional<ParticleOptions> smallParticle,
                   Optional<ParticleOptions> largeParticle, Optional<Holder<SoundEvent>> sound) implements EnchantmentEntityEffect {
        public static final Codec<Level.ExplosionInteraction> INTERACTION = Codec.STRING.comapFlatMap(
            name -> switch (name) {
                case "none", "trigger" -> DataResult.success(Level.ExplosionInteraction.NONE);
                case "block" -> DataResult.success(Level.ExplosionInteraction.BLOCK);
                case "mob" -> DataResult.success(Level.ExplosionInteraction.MOB);
                case "tnt" -> DataResult.success(Level.ExplosionInteraction.TNT);
                default -> DataResult.error(() -> "Unknown block interaction: " + name);
            },
            interaction -> interaction.name().toLowerCase(java.util.Locale.ROOT));

        public static final MapCodec<Explode> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("attribute_to_user", Codec.BOOL, false).forGetter(Explode::attributeToUser),
            LoggedOptionalField.strict("damage_type", DAMAGE_TYPE).forGetter(Explode::damageType),
            LoggedOptionalField.strict("knockback_multiplier", LevelBasedValue.CODEC).forGetter(Explode::knockbackMultiplier),
            LoggedOptionalField.strict("immune_blocks", RegistryCodecs.homogeneousList(Registries.BLOCK)).forGetter(Explode::immuneBlocks),
            LoggedOptionalField.strict("offset", Vec3.CODEC, Vec3.ZERO).forGetter(Explode::offset),
            LevelBasedValue.CODEC.fieldOf("radius").forGetter(Explode::radius),
            LoggedOptionalField.strict("create_fire", Codec.BOOL, false).forGetter(Explode::createFire),
            INTERACTION.fieldOf("block_interaction").forGetter(Explode::blockInteraction),
            LoggedOptionalField.strict("small_particle", ModernCodecs.PARTICLE).forGetter(Explode::smallParticle),
            LoggedOptionalField.strict("large_particle", ModernCodecs.PARTICLE).forGetter(Explode::largeParticle),
            LoggedOptionalField.strict("sound", SOUND).forGetter(Explode::sound)
        ).apply(i, Explode::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            Vec3 at = position.add(offset);
            DamageSource source = damageType.map(type -> attributeToUser ? new DamageSource(type, entity) : new DamageSource(type, at)).orElse(null);
            EnchantmentExplosionCalculator calculator = new EnchantmentExplosionCalculator(
                blockInteraction != Level.ExplosionInteraction.NONE, damageType.isPresent(),
                knockbackMultiplier.map(value -> value.calculate(enchantmentLevel)).orElse(null), immuneBlocks.orElse(null));
            boolean vanillaVisuals = smallParticle.filter(p -> p.getType() == ParticleTypes.EXPLOSION).isPresent()
                && largeParticle.filter(p -> p.getType() == ParticleTypes.EXPLOSION_EMITTER).isPresent()
                && sound.filter(s -> s.value() == SoundEvents.GENERIC_EXPLODE).isPresent();
            Backports.explode(level, attributeToUser ? entity : null, source, calculator, at, Math.max(radius.calculate(enchantmentLevel), 0.0F),
                createFire, blockInteraction, smallParticle.orElse(null), largeParticle.orElse(null), sound.orElse(null), vanillaVisuals);
        }

        @Override
        public MapCodec<Explode> codec() {
            return CODEC;
        }
    }

    record Ignite(LevelBasedValue duration) implements EnchantmentEntityEffect {
        public static final MapCodec<Ignite> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("duration").forGetter(Ignite::duration)
        ).apply(i, Ignite::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            Backports.igniteForSeconds(entity, duration.calculate(enchantmentLevel));
        }

        @Override
        public MapCodec<Ignite> codec() {
            return CODEC;
        }
    }

    record PlaySound(List<Holder<SoundEvent>> sounds, FloatProvider volume, FloatProvider pitch) implements EnchantmentEntityEffect {
        private static final Codec<List<Holder<SoundEvent>>> SOUNDS = Codec.either(SOUND, ExtraCodecs.nonEmptyList(SOUND.listOf())).comapFlatMap(
            either -> either.map(single -> DataResult.success(List.of(single)), list -> list.size() <= 255
                ? DataResult.success(list)
                : DataResult.error(() -> "List is too long: " + list.size() + ", expected range [1-255]")),
            list -> list.size() == 1 ? Either.left(list.get(0)) : Either.right(list));

        public static final MapCodec<PlaySound> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            SOUNDS.fieldOf("sound").forGetter(PlaySound::sounds),
            ModernCodecs.flattened(FloatProvider.codec(1.0E-5F, 10.0F)).fieldOf("volume").forGetter(PlaySound::volume),
            ModernCodecs.flattened(FloatProvider.codec(1.0E-5F, 2.0F)).fieldOf("pitch").forGetter(PlaySound::pitch)
        ).apply(i, PlaySound::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            if (entity.isSilent()) return;
            RandomSource random = EnchantmentHooks.random(entity);
            Holder<SoundEvent> sound = sounds.get(Mth.clamp(enchantmentLevel - 1, 0, sounds.size() - 1));
            level.playSeededSound(null, position.x, position.y, position.z, sound, entity.getSoundSource(),
                volume.sample(random), pitch.sample(random), random.nextLong());
        }

        @Override
        public MapCodec<PlaySound> codec() {
            return CODEC;
        }
    }

    record ReplaceBlock(Vec3i offset, Optional<BlockPredicate> predicate, BlockStateProvider blockState,
                        Optional<GameEvent> triggerGameEvent) implements EnchantmentEntityEffect {
        public static final MapCodec<ReplaceBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.strict("offset", Vec3i.CODEC, Vec3i.ZERO).forGetter(ReplaceBlock::offset),
            LoggedOptionalField.strict("predicate", BlockPredicate.CODEC).forGetter(ReplaceBlock::predicate),
            ModernCodecs.flattened(BlockStateProvider.CODEC).fieldOf("block_state").forGetter(ReplaceBlock::blockState),
            LoggedOptionalField.strict("trigger_game_event", GAME_EVENT).forGetter(ReplaceBlock::triggerGameEvent)
        ).apply(i, ReplaceBlock::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            BlockPos pos = BlockPos.containing(position).offset(offset);
            if (predicate.map(test -> test.test(level, pos)).orElse(true)
                && level.setBlockAndUpdate(pos, blockState.getState(EnchantmentHooks.random(entity), pos))) {
                triggerGameEvent.ifPresent(event -> level.gameEvent(entity, event, pos));
            }
        }

        @Override
        public MapCodec<ReplaceBlock> codec() {
            return CODEC;
        }
    }

    record ReplaceDisk(LevelBasedValue radius, LevelBasedValue height, Vec3i offset, Optional<BlockPredicate> predicate,
                       BlockStateProvider blockState, Optional<GameEvent> triggerGameEvent) implements EnchantmentEntityEffect {
        public static final MapCodec<ReplaceDisk> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("radius").forGetter(ReplaceDisk::radius),
            LevelBasedValue.CODEC.fieldOf("height").forGetter(ReplaceDisk::height),
            LoggedOptionalField.strict("offset", Vec3i.CODEC, Vec3i.ZERO).forGetter(ReplaceDisk::offset),
            LoggedOptionalField.strict("predicate", BlockPredicate.CODEC).forGetter(ReplaceDisk::predicate),
            ModernCodecs.flattened(BlockStateProvider.CODEC).fieldOf("block_state").forGetter(ReplaceDisk::blockState),
            LoggedOptionalField.strict("trigger_game_event", GAME_EVENT).forGetter(ReplaceDisk::triggerGameEvent)
        ).apply(i, ReplaceDisk::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            BlockPos center = BlockPos.containing(position).offset(offset);
            RandomSource random = EnchantmentHooks.random(entity);
            int r = (int) radius.calculate(enchantmentLevel);
            int h = (int) height.calculate(enchantmentLevel);
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, 0, -r), center.offset(r, Math.min(h - 1, 0), r))) {
                if (pos.distToCenterSqr(position.x, pos.getY() + 0.5, position.z) < Mth.square(r)
                    && predicate.map(test -> test.test(level, pos)).orElse(true)
                    && level.setBlockAndUpdate(pos, blockState.getState(random, pos))) {
                    BlockPos placed = pos.immutable();
                    triggerGameEvent.ifPresent(event -> level.gameEvent(entity, event, placed));
                }
            }
        }

        @Override
        public MapCodec<ReplaceDisk> codec() {
            return CODEC;
        }
    }

    record RunFunction(ResourceLocation function) implements EnchantmentEntityEffect {
        private static final Logger LOGGER = LogUtils.getLogger();
        public static final MapCodec<RunFunction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("function").forGetter(RunFunction::function)
        ).apply(i, RunFunction::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            MinecraftServer server = level.getServer();
            ServerFunctionManager functions = server.getFunctions();
            Optional<CommandFunction> found = functions.get(function);
            if (found.isEmpty()) {
                LOGGER.error("Enchantment run_function effect failed for non-existent function {}", function);
                return;
            }
            CommandSourceStack source = server.createCommandSourceStack()
                .withPermission(2)
                .withSuppressedOutput()
                .withEntity(entity)
                .withLevel(level)
                .withPosition(position)
                .withRotation(entity.getRotationVector());
            functions.execute(found.get(), source);
        }

        @Override
        public MapCodec<RunFunction> codec() {
            return CODEC;
        }
    }

    record SetBlockProperties(Map<String, String> properties, Vec3i offset, Optional<GameEvent> triggerGameEvent) implements EnchantmentEntityEffect {
        public static final MapCodec<SetBlockProperties> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("properties").forGetter(SetBlockProperties::properties),
            LoggedOptionalField.strict("offset", Vec3i.CODEC, Vec3i.ZERO).forGetter(SetBlockProperties::offset),
            LoggedOptionalField.strict("trigger_game_event", GAME_EVENT).forGetter(SetBlockProperties::triggerGameEvent)
        ).apply(i, SetBlockProperties::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            BlockPos pos = BlockPos.containing(position).offset(offset);
            BlockState current = entity.level().getBlockState(pos);
            BlockState updated = applyProperties(current, properties);
            if (!current.equals(updated) && entity.level().setBlock(pos, updated, 3)) {
                triggerGameEvent.ifPresent(event -> level.gameEvent(entity, event, pos));
            }
        }

        public static BlockState applyProperties(BlockState state, Map<String, String> properties) {
            StateDefinition<Block, BlockState> definition = state.getBlock().getStateDefinition();
            for (Map.Entry<String, String> entry : properties.entrySet()) {
                Property<?> property = definition.getProperty(entry.getKey());
                if (property != null) state = withValue(state, property, entry.getValue());
            }
            return state;
        }

        private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String value) {
            return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
        }

        @Override
        public MapCodec<SetBlockProperties> codec() {
            return CODEC;
        }
    }

    record SpawnParticles(ParticleOptions particle, PositionSource horizontalPosition, PositionSource verticalPosition,
                          VelocitySource horizontalVelocity, VelocitySource verticalVelocity, FloatProvider speed) implements EnchantmentEntityEffect {
        public static final MapCodec<SpawnParticles> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ModernCodecs.PARTICLE.fieldOf("particle").forGetter(SpawnParticles::particle),
            PositionSource.CODEC.fieldOf("horizontal_position").forGetter(SpawnParticles::horizontalPosition),
            PositionSource.CODEC.fieldOf("vertical_position").forGetter(SpawnParticles::verticalPosition),
            VelocitySource.CODEC.fieldOf("horizontal_velocity").forGetter(SpawnParticles::horizontalVelocity),
            VelocitySource.CODEC.fieldOf("vertical_velocity").forGetter(SpawnParticles::verticalVelocity),
            LoggedOptionalField.strict("speed", ModernCodecs.flattened(FloatProvider.CODEC), ConstantFloat.ZERO).forGetter(SpawnParticles::speed)
        ).apply(i, SpawnParticles::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            RandomSource random = EnchantmentHooks.random(entity);
            Vec3 movement = Backports.knownMovement(entity);
            float width = entity.getBbWidth();
            float height = entity.getBbHeight();
            level.sendParticles(particle,
                horizontalPosition.coordinate(position.x, position.x, width, random),
                verticalPosition.coordinate(position.y, position.y + height / 2.0F, height, random),
                horizontalPosition.coordinate(position.z, position.z, width, random),
                0,
                horizontalVelocity.velocity(movement.x, random),
                verticalVelocity.velocity(movement.y, random),
                horizontalVelocity.velocity(movement.z, random),
                speed.sample(random));
        }

        @Override
        public MapCodec<SpawnParticles> codec() {
            return CODEC;
        }

        public enum PositionSourceType implements StringRepresentable {
            ENTITY_POSITION("entity_position"),
            BOUNDING_BOX("in_bounding_box");

            public static final Codec<PositionSourceType> CODEC = StringRepresentable.fromEnum(PositionSourceType::values);

            private final String id;

            PositionSourceType(String id) {
                this.id = id;
            }

            public double coordinate(double position, double center, float size, RandomSource random) {
                return this == ENTITY_POSITION ? position : center + (random.nextDouble() - 0.5) * size;
            }

            @Override
            public String getSerializedName() {
                return id;
            }
        }

        public record PositionSource(PositionSourceType type, float offset, float scale) {
            public static final Codec<PositionSource> CODEC = ExtraCodecs.validate(RecordCodecBuilder.<PositionSource>create(i -> i.group(
                PositionSourceType.CODEC.fieldOf("type").forGetter(PositionSource::type),
                LoggedOptionalField.strict("offset", Codec.FLOAT, 0.0F).forGetter(PositionSource::offset),
                LoggedOptionalField.strict("scale", ExtraCodecs.POSITIVE_FLOAT, 1.0F).forGetter(PositionSource::scale)
            ).apply(i, PositionSource::new)), source -> source.type == PositionSourceType.ENTITY_POSITION && source.scale != 1.0F
                ? DataResult.error(() -> "Cannot scale an entity position coordinate source")
                : DataResult.success(source));

            public double coordinate(double position, double center, float size, RandomSource random) {
                return type.coordinate(position, center, size * scale, random) + offset;
            }
        }

        public record VelocitySource(float movementScale, FloatProvider base) {
            public static final Codec<VelocitySource> CODEC = RecordCodecBuilder.create(i -> i.group(
                LoggedOptionalField.strict("movement_scale", Codec.FLOAT, 0.0F).forGetter(VelocitySource::movementScale),
                LoggedOptionalField.strict("base", ModernCodecs.flattened(FloatProvider.CODEC), ConstantFloat.ZERO).forGetter(VelocitySource::base)
            ).apply(i, VelocitySource::new));

            public double velocity(double movement, RandomSource random) {
                return movement * movementScale + base.sample(random);
            }
        }
    }

    record SummonEntity(HolderSet<EntityType<?>> entityTypes, boolean joinTeam) implements EnchantmentEntityEffect {
        public static final MapCodec<SummonEntity> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            RegistryCodecs.homogeneousList(Registries.ENTITY_TYPE).fieldOf("entity").forGetter(SummonEntity::entityTypes),
            LoggedOptionalField.strict("join_team", Codec.BOOL, false).forGetter(SummonEntity::joinTeam)
        ).apply(i, SummonEntity::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            BlockPos pos = BlockPos.containing(position);
            if (!Level.isInSpawnableBounds(pos)) return;
            Optional<Holder<EntityType<?>>> type = entityTypes.getRandomElement(level.getRandom());
            if (type.isEmpty()) return;
            Entity spawned = type.get().value().spawn(level, pos, MobSpawnType.TRIGGERED);
            if (spawned == null) return;
            if (spawned instanceof LightningBolt bolt && item.owner() instanceof ServerPlayer player) bolt.setCause(player);
            if (joinTeam && entity.getTeam() instanceof PlayerTeam team) {
                level.getScoreboard().addPlayerToTeam(spawned.getScoreboardName(), team);
            }
            spawned.moveTo(position.x, position.y, position.z, spawned.getYRot(), spawned.getXRot());
        }

        @Override
        public MapCodec<SummonEntity> codec() {
            return CODEC;
        }
    }

    record ApplyExhaustion(LevelBasedValue amount) implements EnchantmentEntityEffect {
        public static final MapCodec<ApplyExhaustion> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("amount").forGetter(ApplyExhaustion::amount)
        ).apply(i, ApplyExhaustion::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            if (entity instanceof Player player) player.causeFoodExhaustion(amount.calculate(enchantmentLevel));
        }

        @Override
        public MapCodec<ApplyExhaustion> codec() {
            return CODEC;
        }
    }

    record ApplyImpulse(Vec3 direction, Vec3 coordinateScale, LevelBasedValue magnitude) implements EnchantmentEntityEffect {
        public static final MapCodec<ApplyImpulse> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Vec3.CODEC.fieldOf("direction").forGetter(ApplyImpulse::direction),
            Vec3.CODEC.fieldOf("coordinate_scale").forGetter(ApplyImpulse::coordinateScale),
            LevelBasedValue.CODEC.fieldOf("magnitude").forGetter(ApplyImpulse::magnitude)
        ).apply(i, ApplyImpulse::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            Quaternionf look = new Quaternionf().rotationY(-entity.getYRot() * Mth.DEG_TO_RAD).rotateX(entity.getXRot() * Mth.DEG_TO_RAD);
            Vector3d impulse = look.transform(direction.x, direction.y, direction.z, new Vector3d())
                .mul(coordinateScale.x, coordinateScale.y, coordinateScale.z)
                .mul(magnitude.calculate(enchantmentLevel));
            entity.setDeltaMovement(entity.getDeltaMovement().add(impulse.x, impulse.y, impulse.z));
            if (entity instanceof ServerPlayer player) {
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(entity));
                entity.hurtMarked = false;
            } else {
                entity.hurtMarked = true;
            }
        }

        @Override
        public MapCodec<ApplyImpulse> codec() {
            return CODEC;
        }
    }

    record ChangeItemDamage(LevelBasedValue amount) implements EnchantmentEntityEffect {
        public static final MapCodec<ChangeItemDamage> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            LevelBasedValue.CODEC.fieldOf("amount").forGetter(ChangeItemDamage::amount)
        ).apply(i, ChangeItemDamage::new));

        @Override
        public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
            if (!item.itemStack().isDamageableItem()) return;
            ServerPlayer player = item.owner() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
            Backports.hurtAndBreak(item.itemStack(), (int) amount.calculate(enchantmentLevel), level, player, item.onBreak());
        }

        @Override
        public MapCodec<ChangeItemDamage> codec() {
            return CODEC;
        }
    }
}
