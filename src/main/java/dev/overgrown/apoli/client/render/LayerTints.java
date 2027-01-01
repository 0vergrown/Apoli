package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.power.builtin.ModelColorPower;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class LayerTints {
    private LayerTints() {}

    private static final float[] TINT = new float[PartTints.STRIDE];

    @Nullable
    public static MultiBufferSource tinted(@Nullable Entity source, int layer, MultiBufferSource buffers) {
        List<ModelColorPower.PartColor> partColors = ModelColorState.partColors(source);
        float red = 1F;
        float green = 1F;
        float blue = 1F;
        float alpha = 1F;
        float white = 0F;
        for (int i = 0; i < partColors.size(); i++) {
            ModelColorPower.PartColor partColor = partColors.get(i);
            if ((partColor.part().sided(source).attachments() & layer) == 0) continue;
            partColor.tint().resolve(source, TINT);
            red *= TINT[0];
            green *= TINT[1];
            blue *= TINT[2];
            alpha *= TINT[3];
            white = Math.max(white, TINT[4]);
        }
        if (red == 1F && green == 1F && blue == 1F && alpha == 1F && white == 0F) return buffers;
        return alpha <= 0F ? null : new TintedBuffers(buffers, new float[]{red, green, blue, alpha, white});
    }
}
