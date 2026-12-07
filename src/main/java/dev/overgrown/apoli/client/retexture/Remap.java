package dev.overgrown.apoli.client.retexture;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One set of swaps applied to quads: each quad that uses a swapped texture is copied once with its texture
 * coordinates moved onto the replacement's spot in the atlas. An overlay keeps the original quad and adds the copy
 * right after it, so the new texture is drawn on top. Quads of baked models never change, so the copies are kept, up to
 * a limit for models that make new quads every time.
 * Chunk building runs on several threads, hence the concurrent maps.
 */
final class Remap {
    /** What a sprite is drawn as: the same sprite, a replacement, or the original with a replacement over it. */
    record Entry(TextureAtlasSprite to, boolean overlay) {}

    private final Retexture owner;
    @Nullable private final Item item;
    @Nullable private final BlockState state;
    private final long mask;
    private final Map<TextureAtlasSprite, Entry> sprites = new ConcurrentHashMap<>();
    private final Map<BakedQuad, BakedQuad> quads = new ConcurrentHashMap<>();

    Remap(Retexture owner, @Nullable Item item, @Nullable BlockState state, long mask) {
        this.owner = owner;
        this.item = item;
        this.state = state;
        this.mask = mask;
    }

    Entry entry(TextureAtlasSprite from) {
        Entry known = sprites.get(from);
        if (known != null) return known;
        return sprites.computeIfAbsent(from, s -> {
            Retexture.Hit hit = owner.sprite(s.contents().name(), item, state, mask);
            if (hit == null || hit.to().equals(s.contents().name())) return new Entry(s, false);
            TextureAtlasSprite sprite = Retexture.atlasSprite(hit.to());
            if (sprite == null) return new Entry(s, false);
            // An overlay with no clear pixels would hide the original completely, so it's drawn as a plain swap.
            return new Entry(sprite, hit.overlay() && SeeThrough.hasClearPixels(sprite));
        });
    }

    /** The sprite to use where only one can be shown (particles): an overlay keeps the original. */
    TextureAtlasSprite sprite(TextureAtlasSprite from) {
        Entry e = entry(from);
        return e.overlay ? from : e.to;
    }

    List<BakedQuad> quads(List<BakedQuad> in) {
        List<BakedQuad> out = null;
        for (int i = 0; i < in.size(); i++) {
            BakedQuad q = in.get(i);
            Entry e = entry(q.getSprite());
            if (e.to == q.getSprite()) {
                if (out != null) out.add(q);
                continue;
            }
            if (out == null) {
                out = new ArrayList<>(in.size() + 4);
                for (int j = 0; j < i; j++) out.add(in.get(j));
            }
            BakedQuad moved = quads.get(q);
            if (moved == null) {
                moved = move(q, q.getSprite(), e.to, e.overlay);
                // Models that make new quads every time (connected textures) would fill this up forever.
                if (quads.size() > Retexture.CACHE_LIMIT) quads.clear();
                quads.put(q, moved);
            }
            if (e.overlay) out.add(q);
            out.add(moved);
        }
        return out == null ? in : out;
    }

    private static BakedQuad move(BakedQuad q, TextureAtlasSprite from, TextureAtlasSprite to, boolean overlay) {
        int[] v = q.getVertices().clone();
        float fu = from.getU1() - from.getU0(), fv = from.getV1() - from.getV0();
        float tu = to.getU1() - to.getU0(), tv = to.getV1() - to.getV0();
        for (int base = 0; base + IQuadTransformer.STRIDE <= v.length; base += IQuadTransformer.STRIDE) {
            float u = Float.intBitsToFloat(v[base + IQuadTransformer.UV0]);
            float w = Float.intBitsToFloat(v[base + IQuadTransformer.UV0 + 1]);
            float nu = to.getU0() + (fu == 0 ? 0 : (u - from.getU0()) / fu) * tu;
            float nw = to.getV0() + (fv == 0 ? 0 : (w - from.getV0()) / fv) * tv;
            v[base + IQuadTransformer.UV0] = Float.floatToRawIntBits(nu);
            v[base + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(nw);
        }
        // An overlay brings its own colors, so it isn't tinted like grass or leaves underneath it.
        return new BakedQuad(v, overlay ? -1 : q.getTintIndex(), q.getDirection(), to, q.isShade(), q.hasAmbientOcclusion());
    }
}
