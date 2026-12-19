package dev.overgrown.apoli.enchantment;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

public final class EffectComponent<T> {
    private final ResourceLocation id;
    private final Codec<T> codec;
    private final int index;
    private final boolean client;

    EffectComponent(ResourceLocation id, Codec<T> codec, int index, boolean client) {
        this.id = id;
        this.codec = codec;
        this.index = index;
        this.client = client;
    }

    public ResourceLocation id() {
        return id;
    }

    public Codec<T> codec() {
        return codec;
    }

    public int index() {
        return index;
    }

    public boolean client() {
        return client;
    }

    @Override
    public String toString() {
        return id.toString();
    }
}
