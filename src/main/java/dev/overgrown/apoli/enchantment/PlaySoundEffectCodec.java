package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.item.enchantment.effects.PlaySoundEffect;

import java.util.stream.Stream;

public final class PlaySoundEffectCodec extends MapCodec<EnchantmentEntityEffect> {
    private final MapCodec<PlaySoundEffect> single;

    private PlaySoundEffectCodec(MapCodec<PlaySoundEffect> single) {
        this.single = single;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static MapCodec<PlaySoundEffect> wrap(MapCodec<PlaySoundEffect> single) {
        return (MapCodec) new PlaySoundEffectCodec(single);
    }

    @Override
    public <T> Stream<T> keys(DynamicOps<T> ops) {
        return single.keys(ops);
    }

    @Override
    public <T> DataResult<EnchantmentEntityEffect> decode(DynamicOps<T> ops, MapLike<T> input) {
        T sound = input.get("sound");
        if (sound != null && ops.getStream(sound).result().isPresent()) {
            return LeveledPlaySoundEffect.MAP_CODEC.decode(ops, input).map(effect -> effect);
        }
        return single.decode(ops, input).map(effect -> effect);
    }

    @Override
    public <T> RecordBuilder<T> encode(EnchantmentEntityEffect input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        if (input instanceof LeveledPlaySoundEffect leveled) return LeveledPlaySoundEffect.MAP_CODEC.encode(leveled, ops, prefix);
        return single.encode((PlaySoundEffect) input, ops, prefix);
    }

    @Override
    public String toString() {
        return "PlaySoundEffectCodec[" + single + "]";
    }
}
