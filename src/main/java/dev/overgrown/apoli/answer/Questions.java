package dev.overgrown.apoli.answer;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

public final class Questions {
    private static final ThreadLocal<Questions> CURRENT = new ThreadLocal<>();

    private final List<Question> found = new ArrayList<>(4);
    private final List<ResourceLocation> powers = new ArrayList<>(2);
    private final List<String> tags = new ArrayList<>(2);
    private final boolean received;

    private Questions(boolean received) {
        this.received = received;
    }

    public static @Nullable Questions current() {
        return CURRENT.get();
    }

    public boolean received() {
        return received;
    }

    public int mark() {
        return found.size();
    }

    public void add(Question question) {
        found.add(question);
    }

    public void follow(ResourceLocation power) {
        powers.add(power);
    }

    public void follow(List<String> tagged) {
        tags.addAll(tagged);
    }

    public List<Question> take(int mark) {
        if (found.size() <= mark) return List.of();
        List<Question> inner = found.subList(mark, found.size());
        List<Question> taken = List.copyOf(inner);
        inner.clear();
        for (int i = 0; i < taken.size(); i++) taken.get(i).joinAnother();
        return taken;
    }

    private Asked asked() {
        if (received || found.isEmpty() && powers.isEmpty() && tags.isEmpty()) return Asked.NONE;
        return new Asked(List.copyOf(found), List.copyOf(powers), List.copyOf(tags));
    }

    public static void receiving(Runnable decoding) {
        Questions outer = CURRENT.get();
        CURRENT.set(new Questions(true));
        try {
            decoding.run();
        } finally {
            leaveFor(outer);
        }
    }

    private static void leaveFor(@Nullable Questions outer) {
        if (outer == null) CURRENT.remove();
        else CURRENT.set(outer);
    }

    public static <T> MapCodec<T> gathering(MapCodec<T> codec, BiFunction<T, Asked, T> attach) {
        return new MapCodec<>() {
            @Override
            public <S> Stream<S> keys(DynamicOps<S> ops) {
                return codec.keys(ops);
            }

            @Override
            public <S> DataResult<T> decode(DynamicOps<S> ops, MapLike<S> input) {
                Questions outer = CURRENT.get();
                Questions own = new Questions(outer != null && outer.received);
                CURRENT.set(own);
                try {
                    return codec.decode(ops, input).map(value -> attach.apply(value, own.asked()));
                } finally {
                    leaveFor(outer);
                }
            }

            @Override
            public <S> RecordBuilder<S> encode(T input, DynamicOps<S> ops, RecordBuilder<S> prefix) {
                return codec.encode(input, ops, prefix);
            }
        };
    }

    public static <T> Codec<T> apart(Codec<T> codec) {
        return after(codec, (value, questions, mark) -> questions.take(mark));
    }

    public static <T> Codec<T> marking(Codec<T> codec, Function<T, KnownBy> knownBy) {
        return after(codec, (value, questions, mark) -> {
            KnownBy own = knownBy.apply(value);
            if (own != KnownBy.EVERYONE) questions.add(new Question(0L, own, List.of(), false, null));
        });
    }

    static List<ResourceLocation> join(List<ResourceLocation> first, List<ResourceLocation> second) {
        if (first.isEmpty()) return second;
        if (second.isEmpty()) return first;
        List<ResourceLocation> both = new ArrayList<>(first);
        both.addAll(second);
        return List.copyOf(both);
    }

    @FunctionalInterface
    private interface Decoded<T> {
        void accept(T value, Questions questions, int mark);
    }

    private static <T> Codec<T> after(Codec<T> codec, Decoded<T> decoded) {
        return new Codec<>() {
            @Override
            public <S> DataResult<Pair<T, S>> decode(DynamicOps<S> ops, S input) {
                Questions questions = CURRENT.get();
                if (questions == null) return codec.decode(ops, input);
                int mark = questions.mark();
                DataResult<Pair<T, S>> result = codec.decode(ops, input);
                return result.map(pair -> {
                    decoded.accept(pair.getFirst(), questions, mark);
                    return pair;
                });
            }

            @Override
            public <S> DataResult<S> encode(T input, DynamicOps<S> ops, S prefix) {
                return codec.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return codec.toString();
            }
        };
    }
}
