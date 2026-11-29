package dev.overgrown.apoli.compat.exposure;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.power.PowerType;

public final class PicturePowerType<C> extends PowerType<C> {
    private final MapCodec<C> codec;

    public PicturePowerType(MapCodec<C> codec) {
        this.codec = codec;
    }

    @Override
    public MapCodec<C> configCodec() {
        return codec;
    }
}
