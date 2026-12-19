package dev.overgrown.apoli.brewing;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

public sealed interface ResolvableInt permits ResolvableInt.Constant, ResolvableInt.Reference {
    Codec<ResolvableInt> CODEC = Codec.either(Codec.INT, ResourceLocation.CODEC)
        .xmap(either -> either.<ResolvableInt>map(Constant::new, Reference::new), ResolvableInt::unwrap);

    int get(int defaultValue);

    static ResolvableInt reference(ResourceLocation key) {
        return new Reference(key);
    }

    private static Either<Integer, ResourceLocation> unwrap(ResolvableInt value) {
        return value instanceof Constant constant ? Either.left(constant.value()) : Either.right(((Reference) value).key());
    }

    record Constant(int value) implements ResolvableInt {
        @Override
        public int get(int defaultValue) {
            return value;
        }
    }

    record Reference(ResourceLocation key) implements ResolvableInt {
        @Override
        public int get(int defaultValue) {
            return ContextNumbers.intValue(key, defaultValue);
        }
    }
}
