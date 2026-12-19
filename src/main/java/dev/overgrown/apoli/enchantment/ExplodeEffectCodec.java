package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.ExplodeEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class ExplodeEffectCodec {
    private ExplodeEffectCodec() {}

    public static final MapCodec<ExplodeEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.BOOL.optionalFieldOf("attribute_to_user", false).forGetter(ExplodeEffect::attributeToUser),
        DamageType.CODEC.optionalFieldOf("damage_type").forGetter(ExplodeEffect::damageType),
        LevelBasedValue.CODEC.optionalFieldOf("knockback_multiplier").forGetter(ExplodeEffect::knockbackMultiplier),
        RegistryCodecs.homogeneousList(Registries.BLOCK).optionalFieldOf("immune_blocks").forGetter(ExplodeEffect::immuneBlocks),
        Vec3.CODEC.optionalFieldOf("offset", Vec3.ZERO).forGetter(ExplodeEffect::offset),
        LevelBasedValue.CODEC.fieldOf("radius").forGetter(ExplodeEffect::radius),
        Codec.BOOL.optionalFieldOf("create_fire", false).forGetter(ExplodeEffect::createFire),
        Level.ExplosionInteraction.CODEC.fieldOf("block_interaction").forGetter(ExplodeEffect::blockInteraction),
        ParticleTypes.CODEC.optionalFieldOf("small_particle").forGetter(effect -> particle(effect.smallParticle())),
        ParticleTypes.CODEC.optionalFieldOf("large_particle").forGetter(effect -> particle(effect.largeParticle())),
        Codec.PASSTHROUGH.optionalFieldOf("block_particles").forGetter(effect -> Optional.<Dynamic<?>>empty()),
        SoundEvent.CODEC.optionalFieldOf("sound").forGetter(effect -> sound(effect.sound()))
    ).apply(i, (attributeToUser, damageType, knockback, immuneBlocks, offset, radius, createFire, interaction,
                small, large, blockParticles, sound) -> new ExplodeEffect(attributeToUser, damageType, knockback, immuneBlocks,
        offset, radius, createFire, interaction,
        small.orElseGet(Markers::noParticle), large.orElseGet(Markers::noParticle), sound.orElseGet(Markers::noSound))));

    private static Optional<ParticleOptions> particle(ParticleOptions particle) {
        return particle == Markers.noParticle() ? Optional.empty() : Optional.of(particle);
    }

    private static Optional<Holder<SoundEvent>> sound(Holder<SoundEvent> sound) {
        return sound == Markers.noSound() ? Optional.empty() : Optional.of(sound);
    }

    private static final class Markers {
        private static final ParticleOptions NO_PARTICLE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AIR.defaultBlockState());
        private static final Holder<SoundEvent> NO_SOUND = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EMPTY);

        static ParticleOptions noParticle() {
            return NO_PARTICLE;
        }

        static Holder<SoundEvent> noSound() {
            return NO_SOUND;
        }
    }
}
