package dev.overgrown.apoli.client.retexture;

import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.model.SpriteFinder;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * A model drawn with one fixed set of swaps. A plain model is drawn through its quads (the renderer's vanilla path), so
 * the swapped quads are used for placed blocks and items alike. A model that draws through the Fabric renderer API
 * instead (connected textures, emissive layers) keeps doing so, with each quad moved onto its replacement on the way.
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

    /** Moves the quads a renderer API model emits; an overlay can't add a quad here, so those keep the original. */
    private final RenderContext.QuadTransform transform = this::move;

    private boolean move(MutableQuadView quad) {
        TextureAtlasSprite from = spriteFinder().find(quad);
        Remap.Entry e = remap.entry(from);
        if (e.to() == from || e.overlay()) return true;
        TextureAtlasSprite to = e.to();
        float fu = from.getU1() - from.getU0(), fv = from.getV1() - from.getV0();
        float tu = to.getU1() - to.getU0(), tv = to.getV1() - to.getV0();
        for (int i = 0; i < 4; i++) {
            float u = to.getU0() + (fu == 0 ? 0 : (quad.u(i) - from.getU0()) / fu) * tu;
            float v = to.getV0() + (fv == 0 ? 0 : (quad.v(i) - from.getV0()) / fv) * tv;
            quad.uv(i, u, v);
        }
        return true;
    }

    private static SpriteFinder spriteFinder() {
        return SpriteFinder.get(Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS));
    }

    @Override
    public boolean isVanillaAdapter() {
        return original.isVanillaAdapter();
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) {
        if (original.isVanillaAdapter()) {
            BakedModel.super.emitBlockQuads(level, state, pos, random, context);
            return;
        }
        context.pushTransform(transform);
        try {
            original.emitBlockQuads(level, state, pos, random, context);
        } finally {
            context.popTransform();
        }
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        if (original.isVanillaAdapter()) {
            BakedModel.super.emitItemQuads(stack, random, context);
            return;
        }
        context.pushTransform(transform);
        try {
            original.emitItemQuads(stack, random, context);
        } finally {
            context.popTransform();
        }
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
