package dev.overgrown.apoli.compat.gun.power;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.power.PowerType;

public final class GunPowerType<C> extends PowerType<C> {
    private final MapCodec<C> codec;
    private final boolean resolvesForClient;

    public GunPowerType(MapCodec<C> codec) {
        this(codec, false);
    }

    public GunPowerType(MapCodec<C> codec, boolean resolvesForClient) {
        this.codec = codec;
        this.resolvesForClient = resolvesForClient;
    }

    @Override
    public MapCodec<C> configCodec() {
        return codec;
    }

    @Override
    public boolean resolvesForClient() {
        return resolvesForClient;
    }
}
