package dev.overgrown.apoli.brewing;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public sealed interface ResolvableFloat permits ResolvableFloat.Constant, ResolvableFloat.Reference {
    Codec<ResolvableFloat> CODEC = Codec.either(Codec.FLOAT, ResourceLocation.CODEC)
        .xmap(either -> either.<ResolvableFloat>map(Constant::new, Reference::new), ResolvableFloat::unwrap);
    StreamCodec<ByteBuf, ResolvableFloat> STREAM_CODEC = ByteBufCodecs.either(ByteBufCodecs.FLOAT, ResourceLocation.STREAM_CODEC)
        .map(either -> either.<ResolvableFloat>map(Constant::new, Reference::new), ResolvableFloat::unwrap);

    float get(float defaultValue);

    static ResolvableFloat reference(ResourceLocation key) {
        return new Reference(key);
    }

    private static Either<Float, ResourceLocation> unwrap(ResolvableFloat value) {
        return value instanceof Constant constant ? Either.left(constant.value()) : Either.right(((Reference) value).key());
    }

    record Constant(float value) implements ResolvableFloat {
        @Override
        public float get(float defaultValue) {
            return value;
        }
    }

    record Reference(ResourceLocation key) implements ResolvableFloat {
        @Override
        public float get(float defaultValue) {
            return ContextNumbers.floatValue(key, defaultValue);
        }
    }
}
