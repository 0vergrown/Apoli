package dev.overgrown.apoli.client.retexture;

import dev.overgrown.apoli.mixin.retexture.ItemBlockRenderTypesAccessor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A solid block given a texture with clear pixels (a sword on a plank) would show black there, since the solid layer
 * ignores alpha. Such a block is moved to the cutout layer, the way items are drawn, so the clear pixels stay clear.
 * A replaced texture then lets the blocks behind show through; an overlay lets the original texture show through, so
 * the block still looks solid and its neighbors don't need to change.
 */
final class SeeThrough {
    /** Not see-through: the block draws in its own layer. */
    static final SeeThrough NO = new SeeThrough(false, false);

    private static final Map<TextureAtlasSprite, Boolean> CLEAR = new ConcurrentHashMap<>();

    /** Whether the block moves from the solid layer to the cutout layer. */
    private final boolean any;
    /** Whether the blocks behind it show through, rather than only its original texture. */
    private final boolean seeThrough;

    private SeeThrough(boolean any, boolean seeThrough) {
        this.any = any;
        this.seeThrough = seeThrough;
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

    /** The layer the block is drawn in without the swaps; blocks not listed there are solid. */
    static RenderType ownLayer(BlockState state) {
        RenderType type = ItemBlockRenderTypesAccessor.apoli$typeByBlock().get(state.getBlock());
        return type != null ? type : RenderType.solid();
    }

    /** Whether the swaps in remap give this solid block model a texture with clear pixels. */
    static SeeThrough of(BakedModel original, BlockState state, Remap remap) {
        if (ownLayer(state) != RenderType.solid()) return NO;
        RandomSource random = RandomSource.create(42L);
        try {
            boolean clear = false, seeThrough = false;
            for (Direction side : Retexture.SIDES) {
                random.setSeed(42L);
                for (BakedQuad q : original.getQuads(state, side, random)) {
                    Remap.Entry e = remap.entry(q.getSprite());
                    if (e.to() == q.getSprite() || !hasClearPixels(e.to())) continue;
                    clear = true;
                    if (!e.overlay()) seeThrough = true;
                }
            }
            if (clear) return new SeeThrough(true, seeThrough);
        } catch (RuntimeException ignored) {
            // A model that can't be asked without a world: leave its layer alone.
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
}
