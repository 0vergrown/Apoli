package dev.overgrown.apoli.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

@Environment(EnvType.CLIENT)
final class TintedBuffers implements MultiBufferSource {
    private final MultiBufferSource buffers;
    private final float[] tint;

    TintedBuffers(MultiBufferSource buffers, float[] tint) {
        this.buffers = buffers;
        this.tint = tint;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (!type.format().getElements().contains(DefaultVertexFormat.ELEMENT_COLOR)) return buffers.getBuffer(type);
        return new Tinted(buffers.getBuffer(tint[3] < 1F ? BlendedRenderType.of(type) : type), tint);
    }

    private static final class Tinted extends PlainVertices {
        private final float[] tint;

        private Tinted(VertexConsumer consumer, float[] tint) {
            super(consumer);
            this.tint = tint;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int alpha) {
            super.color(scaled(red, tint[0]), scaled(green, tint[1]), scaled(blue, tint[2]), scaled(alpha, tint[3]));
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            super.overlayCoords(tint[4] < 1F ? u : 15, v);
            return this;
        }

        @Override
        public void defaultColor(int red, int green, int blue, int alpha) {
            super.defaultColor(scaled(red, tint[0]), scaled(green, tint[1]), scaled(blue, tint[2]), scaled(alpha, tint[3]));
        }

        @Override
        public void vertex(float x, float y, float z, float red, float green, float blue, float alpha, float u, float v,
                           int overlay, int light, float normalX, float normalY, float normalZ) {
            super.vertex(x, y, z, Math.min(1F, red * tint[0]), Math.min(1F, green * tint[1]), Math.min(1F, blue * tint[2]),
                Math.min(1F, alpha * tint[3]), u, v, tint[4] < 1F ? overlay : ModelColorState.whitened(overlay), light,
                normalX, normalY, normalZ);
        }

        private static int scaled(int channel, float by) {
            return Math.min(255, Math.round(channel * by));
        }
    }
}
