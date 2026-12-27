package dev.overgrown.apoli.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.builtin.entity.PlaySoundAction.Category;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public record SoundSpec(
    ResourceLocation sound,
    Optional<Category> category,
    Optional<Expression> volume,
    Optional<Expression> pitch,
    Optional<Expression> index
) {
    private static final Codec<SoundSpec> OBJECT_CODEC = AliasingMapCodec.wrap(
        RecordCodecBuilder.<SoundSpec>mapCodec(instance -> instance.group(
            IdCodecs.ID.fieldOf("sound").forGetter(SoundSpec::sound),
            LoggedOptionalField.of("category", Category.CODEC).forGetter(SoundSpec::category),
            LoggedOptionalField.of("volume", Expression.FLOAT_OR_EXPR).forGetter(SoundSpec::volume),
            LoggedOptionalField.of("pitch", Expression.FLOAT_OR_EXPR).forGetter(SoundSpec::pitch),
            LoggedOptionalField.of("index", Expression.INT_OR_EXPR).forGetter(SoundSpec::index)
        ).apply(instance, SoundSpec::new)),
        Map.of("id", "sound")
    ).codec();

    public static final Codec<SoundSpec> CODEC = Codec.either(IdCodecs.ID, OBJECT_CODEC).xmap(
        either -> either.map(SoundSpec::of, Function.identity()),
        spec -> spec.isPlain() ? Either.left(spec.sound) : Either.right(spec)
    );

    public static final Codec<List<SoundSpec>> LIST_OR_SINGLE = Codec.either(CODEC, Codec.list(CODEC)).xmap(
        either -> either.map(List::of, Function.identity()),
        list -> list.size() == 1 ? Either.left(list.get(0)) : Either.right(list)
    );

    public static SoundSpec of(ResourceLocation sound) {
        return new SoundSpec(sound, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    private boolean isPlain() {
        return category.isEmpty() && volume.isEmpty() && pitch.isEmpty() && index.isEmpty();
    }

    public float volumeOr(Expression fallback, @Nullable Entity entity) {
        return (float) volume.orElse(fallback).eval(entity);
    }

    public float pitchOr(Expression fallback, @Nullable Entity entity) {
        return (float) pitch.orElse(fallback).eval(entity);
    }

    public int indexOr(Optional<Expression> fallback, @Nullable Entity entity) {
        Optional<Expression> chosen = index.isPresent() ? index : fallback;
        return chosen.isPresent() ? chosen.get().evalInt(entity) : -1;
    }
}
