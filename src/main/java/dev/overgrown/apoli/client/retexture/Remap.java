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

final class Remap {
    record Entry(TextureAtlasSprite to, boolean overlay, boolean seeThrough) {}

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
            if (hit == null || hit.to().equals(s.contents().name())) return new Entry(s, false, false);
            TextureAtlasSprite sprite = Retexture.atlasSprite(hit.to());
            if (sprite == null) return new Entry(s, false, false);
            return new Entry(sprite, hit.overlay() && SeeThrough.hasClearPixels(sprite), hit.seeThrough());
        });
    }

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
        int n = v.length / IQuadTransformer.STRIDE;
        float[] ru = new float[n], rw = new float[n];
        float minU = Float.MAX_VALUE, maxU = -Float.MAX_VALUE, minW = Float.MAX_VALUE, maxW = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            int base = i * IQuadTransformer.STRIDE;
            ru[i] = fu == 0 ? 0 : (Float.intBitsToFloat(v[base + IQuadTransformer.UV0]) - from.getU0()) / fu;
            rw[i] = fv == 0 ? 0 : (Float.intBitsToFloat(v[base + IQuadTransformer.UV0 + 1]) - from.getV0()) / fv;
            minU = Math.min(minU, ru[i]);
            maxU = Math.max(maxU, ru[i]);
            minW = Math.min(minW, rw[i]);
            maxW = Math.max(maxW, rw[i]);
        }
        float su = tileShift(minU, maxU), sw = tileShift(minW, maxW);
        for (int i = 0; i < n; i++) {
            int base = i * IQuadTransformer.STRIDE;
            v[base + IQuadTransformer.UV0] = Float.floatToRawIntBits(to.getU0() + onto(ru[i], su) * tu);
            v[base + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(to.getV0() + onto(rw[i], sw) * tv);
        }
        return new BakedQuad(v, overlay ? -1 : q.getTintIndex(), q.getDirection(), to, q.isShade(), q.hasAmbientOcclusion());
    }

    static float tileShift(float min, float max) {
        return min < -EDGE || max > 1 + EDGE ? (float) Math.floor(min + EDGE) : 0;
    }

    private static final float EDGE = 1e-3F;

    static float onto(float fraction, float shift) {
        return Math.min(1, Math.max(0, fraction - shift));
    }
}
