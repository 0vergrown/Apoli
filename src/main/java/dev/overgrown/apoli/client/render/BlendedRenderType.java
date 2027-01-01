package dev.overgrown.apoli.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;

import java.util.Optional;
import java.util.function.Function;

@OnlyIn(Dist.CLIENT)
final class BlendedRenderType extends RenderType {
    private static final Function<RenderType, RenderType> BLENDED = Util.memoize(BlendedRenderType::blend);

    private final RenderType opaque;

    private BlendedRenderType(RenderType opaque) {
        super("apoli_blended", opaque.format(), opaque.mode(), opaque.bufferSize(), opaque.affectsCrumbling(), true,
            () -> {
                opaque.setupRenderState();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
            },
            () -> {
                RenderSystem.disableBlend();
                opaque.clearRenderState();
            });
        this.opaque = opaque;
    }

    static RenderType of(RenderType type) {
        return BLENDED.apply(type);
    }

    private static RenderType blend(RenderType type) {
        return type.toString().contains(NO_TRANSPARENCY.toString()) ? new BlendedRenderType(type) : type;
    }

    @Override
    public Optional<RenderType> outline() {
        return opaque.outline();
    }
}
