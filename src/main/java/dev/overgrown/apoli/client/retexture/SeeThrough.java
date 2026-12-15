package dev.overgrown.apoli.client.retexture;

import dev.overgrown.apoli.mixin.retexture.ItemBlockRenderTypesAccessor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class SeeThrough {
    static final SeeThrough NO = new SeeThrough(false, false);

    private static final Map<TextureAtlasSprite, Boolean> CLEAR = new ConcurrentHashMap<>();

    private final boolean any;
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

    static RenderType ownLayer(BlockState state) {
        RenderType type = ItemBlockRenderTypesAccessor.apoli$typeByBlock().get(state.getBlock());
        return type != null ? type : RenderType.solid();
    }

    static SeeThrough of(BakedModel original, BlockState state, Remap remap) {
        if (ownLayer(state) != RenderType.solid()) return NO;
        try {
            boolean clear = false, seeThrough = false;
            for (BakedQuad q : Retexture.sampleQuads(original, state)) {
                Remap.Entry e = remap.entry(q.getSprite());
                if (e.to() == q.getSprite() || !e.overlay() && !e.seeThrough() || !hasClearPixels(e.to())) continue;
                clear = true;
                if (!e.overlay()) seeThrough = true;
            }
            if (clear) return new SeeThrough(true, seeThrough);
        } catch (RuntimeException ignored) {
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
