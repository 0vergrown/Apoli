package dev.overgrown.apoli.codec;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;

import java.util.stream.Stream;

public final class ServerOnly<A> extends MapCodec<A> {
    private final MapCodec<A> codec;

    private ServerOnly(MapCodec<A> codec) {
        this.codec = codec;
    }

    public static <A> MapCodec<A> of(MapCodec<A> codec) {
        return new ServerOnly<>(codec);
    }

    @Override
    public <T> Stream<T> keys(DynamicOps<T> ops) {
        return this.codec.keys(ops);
    }

    @Override
    public <T> DataResult<A> decode(DynamicOps<T> ops, MapLike<T> input) {
        return this.codec.decode(ops, input);
    }

    @Override
    public <T> RecordBuilder<T> encode(A input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        return prefix;
    }

    @Override
    public String toString() {
        return "ServerOnly[" + this.codec + "]";
    }
}
