package dev.overgrown.apoli.compat.gun;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.codec.SingleOrList;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

// Which guns something applies to, by gun ID and by the gun mod's own types. With both, a gun has to match both.
public record GunFilter(List<ResourceLocation> guns, List<String> types) {

    public static final MapCodec<GunFilter> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        LoggedOptionalField.strict("gun", SingleOrList.of(IdCodecs.ID)).forGetter(f -> optional(f.guns())),
        LoggedOptionalField.strict("gun_type", SingleOrList.of(Codec.STRING)).forGetter(f -> optional(f.types()))
    ).apply(i, (guns, types) -> new GunFilter(guns.orElse(List.of()), types.orElse(List.of()))));

    private static <T> Optional<List<T>> optional(List<T> list) {
        return list.isEmpty() ? Optional.empty() : Optional.of(list);
    }

    public boolean test(@Nullable ResourceLocation gun) {
        if (!guns.isEmpty() && (gun == null || !guns.contains(gun))) return false;
        if (types.isEmpty()) return true;
        String type = gun == null ? null : GunBridge.gunType(gun);
        return type != null && types.contains(type);
    }
}
