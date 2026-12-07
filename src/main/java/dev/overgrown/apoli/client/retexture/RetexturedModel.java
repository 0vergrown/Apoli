package dev.overgrown.apoli.client.retexture;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A model drawn with one fixed set of swaps. It's drawn through its quads (the renderer's vanilla path), so the swapped
 * quads are used for placed blocks and items alike.
 */
final class RetexturedModel implements BakedModel {
    final BakedModel original;
    private final Remap remap;
    /** Worked out the first time a placed block asks; items never do. */
    @Nullable private volatile SeeThrough seeThrough;

    RetexturedModel(BakedModel original, Remap remap) {
        this.original = original;
        this.remap = remap;
    }

    SeeThrough seeThrough(BlockState state) {
        SeeThrough s = seeThrough;
        if (s == null) seeThrough = s = SeeThrough.of(original, state, remap);
        return s;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return remap.quads(original.getQuads(state, side, rand));
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return remap.sprite(original.getParticleIcon());
    }

    @Override
    public boolean useAmbientOcclusion() {
        return original.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return original.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return original.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return original.isCustomRenderer();
    }

    @Override
    public ItemTransforms getTransforms() {
        return original.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return original.getOverrides();
    }
}
