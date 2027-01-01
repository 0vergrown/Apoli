package dev.overgrown.apoli.compat.replay;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
public final class RecordedEffects implements StreamCodec<RegistryFriendlyByteBuf, Holder<MobEffect>> {
    private static final int PLAIN_POTION = 0x385DC6;

    private final StreamCodec<RegistryFriendlyByteBuf, Holder<MobEffect>> known;
    private final Map<Integer, Holder<MobEffect>> unknown = new ConcurrentHashMap<>();

    public RecordedEffects(StreamCodec<RegistryFriendlyByteBuf, Holder<MobEffect>> known) {
        this.known = known;
    }

    @Override
    public @NotNull Holder<MobEffect> decode(@NotNull RegistryFriendlyByteBuf buffer) {
        int start = buffer.readerIndex();
        int number = VarInt.read(buffer);
        if (BuiltInRegistries.MOB_EFFECT.byId(number) == null && Replays.mayBeReading()) {
            return unknown.computeIfAbsent(number, missing -> Holder.direct(new Numbered(missing)));
        }
        buffer.readerIndex(start);
        return known.decode(buffer);
    }

    @Override
    public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull Holder<MobEffect> effect) {
        if (effect.value() instanceof Numbered numbered) VarInt.write(buffer, numbered.number);
        else known.encode(buffer, effect);
    }

    private static final class Numbered extends MobEffect {
        private final int number;

        private Numbered(int number) {
            super(MobEffectCategory.NEUTRAL, PLAIN_POTION);
            this.number = number;
        }

        @Override
        public int getColor() {
            MobEffect learned = BuiltInRegistries.MOB_EFFECT.byId(number);
            return learned == null ? PLAIN_POTION : learned.getColor();
        }
    }
}
