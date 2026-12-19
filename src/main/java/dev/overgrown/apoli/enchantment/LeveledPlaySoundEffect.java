package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.item.enchantment.effects.PlaySoundEffect;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public record LeveledPlaySoundEffect(List<Holder<SoundEvent>> soundEvents, FloatProvider volume, FloatProvider pitch)
    implements EnchantmentEntityEffect {
    public static final MapCodec<LeveledPlaySoundEffect> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ExtraCodecs.nonEmptyList(SoundEvent.CODEC.listOf())
            .validate(list -> list.size() <= 255 ? DataResult.success(list)
                : DataResult.error(() -> "List is too long: " + list.size() + ", expected range [1-255]"))
            .fieldOf("sound").forGetter(LeveledPlaySoundEffect::soundEvents),
        FloatProvider.codec(1.0E-5F, 10.0F).fieldOf("volume").forGetter(LeveledPlaySoundEffect::volume),
        FloatProvider.codec(1.0E-5F, 2.0F).fieldOf("pitch").forGetter(LeveledPlaySoundEffect::pitch)
    ).apply(i, LeveledPlaySoundEffect::new));

    @Override
    public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
        if (entity.isSilent()) return;
        RandomSource random = entity.getRandom();
        Holder<SoundEvent> sound = soundEvents.get(Mth.clamp(enchantmentLevel - 1, 0, soundEvents.size() - 1));
        level.playSound(null, position.x(), position.y(), position.z(), sound, entity.getSoundSource(),
            volume.sample(random), pitch.sample(random));
    }

    @Override
    public MapCodec<? extends EnchantmentEntityEffect> codec() {
        return PlaySoundEffect.CODEC;
    }
}
