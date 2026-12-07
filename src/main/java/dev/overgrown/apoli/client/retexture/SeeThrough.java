package dev.overgrown.apoli.client.retexture;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A solid block given a texture with clear pixels (a sword on a plank) would show black there, since the solid layer
 * ignores alpha. Such a block is moved to the cutout layer, the way items are drawn, so the clear pixels stay clear.
 * A replaced texture then lets the blocks behind show through; an overlay lets the original texture show through, so
 * the block still looks solid and its neighbors don't need to change.
 */
final class SeeThrough {
    /** Not see-through: the block draws in its own layers. */
    static final SeeThrough NO = new SeeThrough(false, false, false);

    private static final Map<TextureAtlasSprite, Boolean> CLEAR = new ConcurrentHashMap<>();

    /** Whether the block moves from the solid layer to the cutout layer. */
    private final boolean any;
    /** Whether the blocks behind it show through, rather than only its original texture. */
    private final boolean seeThrough;
    /** Whether the original model had cutout quads of its own besides the solid ones. */
    private final boolean hadCutout;

    private SeeThrough(boolean any, boolean seeThrough, boolean hadCutout) {
        this.any = any;
        this.seeThrough = seeThrough;
        this.hadCutout = hadCutout;
    }

    boolean any() {
        return any;
    }

    boolean seeThrough() {
        return seeThrough;
    }

    static void clear() {
        CLEAR.clear();
    }

    /** Whether the swaps in remap give this solid block model a texture with clear pixels. */
    static SeeThrough of(BakedModel original, BlockState state, Remap remap) {
        RandomSource random = RandomSource.create(42L);
        try {
            ChunkRenderTypeSet types = original.getRenderTypes(state, random, ModelData.EMPTY);
            if (!types.contains(RenderType.solid())) return NO;
            boolean clear = false, seeThrough = false;
            for (BakedQuad q : Retexture.sampleQuads(original, state)) {
                Remap.Entry e = remap.entry(q.getSprite());
                if (e.to() == q.getSprite() || !hasClearPixels(e.to())) continue;
                clear = true;
                if (!e.overlay()) seeThrough = true;
            }
            if (clear) return new SeeThrough(true, seeThrough, types.contains(RenderType.cutout()));
        } catch (RuntimeException ignored) {
            // A model that can't be asked without a world: leave its layers alone.
        }
        return NO;
    }

    static boolean hasClearPixels(TextureAtlasSprite sprite) {
        return CLEAR.computeIfAbsent(sprite, s -> {
            SpriteContents c = s.contents();
            try {
                for (int y = 0; y < c.height(); y++) {
                    for (int x = 0; x < c.width(); x++) if (c.isTransparent(0, x, y)) return true;
                }
            } catch (RuntimeException e) {
                return false;
            }
            return false;
        });
    }

    private record Layers(ChunkRenderTypeSet in, ChunkRenderTypeSet out) {}

    /** The last layers worked out; a model hands out the same set for every block, so this is nearly always a hit. */
    @Nullable private volatile Layers lastLayers;

    /** The model's chunk layers with solid swapped for cutout. */
    ChunkRenderTypeSet layers(ChunkRenderTypeSet types) {
        if (!any() || !types.contains(RenderType.solid())) return types;
        Layers last = lastLayers;
        if (last != null && last.in == types) return last.out;
        List<RenderType> out = new ArrayList<>();
        for (RenderType t : types) if (t != RenderType.solid() && t != RenderType.cutout()) out.add(t);
        out.add(RenderType.cutout());
        ChunkRenderTypeSet set = ChunkRenderTypeSet.of(out);
        lastLayers = new Layers(types, set);
        return set;
    }

    /** The original quads for a layer: the cutout layer now holds what was solid, plus any cutout quads it had. */
    List<BakedQuad> quads(BakedModel original, @Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                          ModelData data, @Nullable RenderType layer) {
        if (!any() || layer != RenderType.cutout()) return original.getQuads(state, side, rand, data, layer);
        List<BakedQuad> solid = original.getQuads(state, side, rand, data, RenderType.solid());
        if (!hadCutout) return solid;
        List<BakedQuad> cutout = original.getQuads(state, side, rand, data, RenderType.cutout());
        if (cutout.isEmpty()) return solid;
        List<BakedQuad> out = new ArrayList<>(solid.size() + cutout.size());
        out.addAll(solid);
        out.addAll(cutout);
        return out;
    }
}
