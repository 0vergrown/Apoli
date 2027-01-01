package dev.overgrown.apoli.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

@OnlyIn(Dist.CLIENT)
final class TintedBuffers implements MultiBufferSource {
    private final MultiBufferSource buffers;
    private final float[] tint;

    TintedBuffers(MultiBufferSource buffers, float[] tint) {
        this.buffers = buffers;
        this.tint = tint;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        if (!type.format().contains(VertexFormatElement.COLOR)) return buffers.getBuffer(type);
        return new Tinted(buffers.getBuffer(tint[3] < 1F ? BlendedRenderType.of(type) : type), tint);
    }

    private static final class Tinted implements VertexConsumer {
        private final VertexConsumer consumer;
        private final float[] tint;

        private Tinted(VertexConsumer consumer, float[] tint) {
            this.consumer = consumer;
            this.tint = tint;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            consumer.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            consumer.setColor(scaled(red, tint[0]), scaled(green, tint[1]), scaled(blue, tint[2]), scaled(alpha, tint[3]));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            consumer.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            consumer.setUv1(tint[4] < 1F ? u : 15, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            consumer.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            consumer.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer misc(VertexFormatElement element, int... rawData) {
            consumer.misc(element, rawData);
            return this;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                              float normalX, float normalY, float normalZ) {
            consumer.addVertex(x, y, z, ModelColorState.multiplied(tint, color), u, v,
                tint[4] < 1F ? overlay : ModelColorState.whitened(overlay), light, normalX, normalY, normalZ);
        }

        private static int scaled(int channel, float by) {
            return Math.min(255, Math.round(channel * by));
        }
    }
}
