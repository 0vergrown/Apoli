package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.access.TintedModelPart;
import dev.overgrown.apoli.client.ClientPowerState;
import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.power.builtin.ModelColorPower;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class ModelColorState {
    private ModelColorState() {}

    private static final int MAX_DEPTH = 8;
    private static final ClientPowerState.TypeHolders HOLDERS = ClientPowerState.holders(ModelColorPower.CANONICAL);
    private static final Frame[] FRAMES = new Frame[MAX_DEPTH];
    private static final List<ModelColorPower.PartColor> SCRATCH = new ArrayList<>(4);
    private static int depth;
    private static boolean nested;
    private static int baseOverlay = OverlayTexture.NO_OVERLAY;
    private static int baseColor = -1;

    public static void begin(Entity rendered, EntityModel<?> model) {
        Frame frame = push();
        Entity source = ClientDisguiseManager.powerSource(rendered);
        frame.rendered = rendered;
        if (frame.resolve(source) && !frame.partColors.isEmpty()) {
            if (model instanceof HumanoidModel<?> humanoid) {
                frame.tints.fill(source, humanoid, frame.partColors, null, null);
            } else {
                frame.tints.fill(source, ModelPartIndex.of(model), frame.partColors);
            }
        }
        nested = frame.tints.nested();
        baseOverlay = OverlayTexture.NO_OVERLAY;
        baseColor = -1;
    }

    public static void beginHand(Entity player, HumanoidModel<?> model, ModelPart arm, ModelPart sleeve) {
        Frame frame = push();
        frame.rendered = player;
        if (frame.resolve(player)) {
            if (!frame.partColors.isEmpty()) frame.tints.fill(player, model, frame.partColors, arm, sleeve);
            if (frame.tinted) {
                frame.tints.multiply(arm, frame.whole);
                frame.tints.multiply(sleeve, frame.whole);
            }
        }
        nested = false;
    }

    public static void end() {
        if (depth == 0) return;
        FRAMES[--depth].tints.clear();
        Frame top = top();
        if (top != null) top.tints.resume();
        nested = top != null && top.tints.nested();
    }

    public static void reset() {
        while (depth > 0) end();
    }

    private static Frame push() {
        if (depth == MAX_DEPTH) reset();
        Frame outer = top();
        if (outer != null) outer.tints.suspend();
        Frame frame = FRAMES[depth];
        if (frame == null) {
            frame = new Frame();
            FRAMES[depth] = frame;
        }
        depth++;
        return frame;
    }

    @Nullable
    private static Frame top() {
        return depth == 0 ? null : FRAMES[depth - 1];
    }

    public static void drawing(int overlay, int color) {
        if (!nested) return;
        baseOverlay = overlay;
        baseColor = color;
    }

    @Nullable
    public static float[] colorFor(@Nullable ModelPart part) {
        return part == null ? null : ((TintedModelPart) (Object) part).apoli$tint();
    }

    public static float alphaFor(@Nullable ModelPart part) {
        float[] color = colorFor(part);
        return color == null ? 1f : color[3];
    }

    public static int overlay(float[] tint, int overlay) {
        int from = tint[PartTints.FROM_BASE] != 0F ? baseOverlay : overlay;
        return tint[4] < 1f ? from : whitened(from);
    }

    public static int color(float[] tint, int color) {
        return multiplied(tint, tint[PartTints.FROM_BASE] != 0F ? baseColor : color);
    }

    public static int whitened(int overlay) {
        return OverlayTexture.pack(15, overlay >> 16 & 0xFFFF);
    }

    public static int multiplied(float[] tint, int color) {
        return FastColor.ARGB32.color(
            Math.min(255, Math.round(FastColor.ARGB32.alpha(color) * tint[3])),
            Math.min(255, Math.round(FastColor.ARGB32.red(color) * tint[0])),
            Math.min(255, Math.round(FastColor.ARGB32.green(color) * tint[1])),
            Math.min(255, Math.round(FastColor.ARGB32.blue(color) * tint[2])));
    }

    @Nullable
    public static float[] tint() {
        Frame top = top();
        return top == null || !top.tinted ? null : top.whole;
    }

    public static boolean whitens() {
        Frame top = top();
        return top != null && top.tinted && top.whole[4] >= 1f;
    }

    public static boolean whitening(Entity rendered) {
        Frame top = top();
        return top != null && top.rendered == rendered && top.whitening;
    }

    public static float minAlpha(Entity rendered) {
        Frame top = top();
        if (top != null && top.rendered == rendered) return top.minAlpha;
        Entity source = ClientDisguiseManager.powerSource(rendered);
        return held(source) ? ModelColorPower.minAlpha(source) : 1f;
    }

    public static float[] whole(@Nullable Entity source) {
        Frame top = top();
        if (top != null && top.source == source) return top.tinted ? top.whole : ModelColorPower.IDENTITY;
        return held(source) ? ModelColorPower.colorFor(source) : ModelColorPower.IDENTITY;
    }

    public static List<ModelColorPower.PartColor> partColors(@Nullable Entity source) {
        Frame top = top();
        if (top != null && top.source == source) return top.partColors;
        SCRATCH.clear();
        if (held(source)) ModelColorPower.collectPartColors(source, SCRATCH);
        return SCRATCH;
    }

    public static void attach(ModelPart part, float[] colours, int at) {
        Frame top = top();
        if (top != null) top.tints.attach(part, colours, at);
    }

    private static boolean held(@Nullable Entity source) {
        return source != null && HOLDERS.contains(source.getId());
    }

    private static final class Frame {
        private final float[] whole = new float[5];
        private final List<ModelColorPower.PartColor> partColors = new ArrayList<>(4);
        private final PartTints tints = new PartTints();
        @Nullable
        private Entity rendered;
        @Nullable
        private Entity source;
        private boolean tinted;
        private boolean whitening;
        private float minAlpha = 1f;

        private boolean resolve(@Nullable Entity source) {
            this.source = source;
            this.tinted = false;
            this.whitening = false;
            this.minAlpha = 1f;
            this.partColors.clear();
            this.tints.clear();
            if (!held(source) || !ModelColorPower.resolve(source, this.whole, this.partColors)) return false;
            this.tinted = this.whole[0] != 1f || this.whole[1] != 1f || this.whole[2] != 1f
                || this.whole[3] != 1f || this.whole[4] != 0f;
            float min = this.whole[3];
            boolean whitening = this.whole[4] >= 1f;
            for (int i = 0; i < this.partColors.size(); i++) {
                ModelColorPower.PartColor partColor = this.partColors.get(i);
                if (partColor.part().isLayer()) continue;
                ModelColorPower.Tint tint = partColor.tint();
                min = Math.min(min, tint.alpha(source));
                if (!whitening && tint.whitens(tint.red(source), tint.green(source), tint.blue(source))) whitening = true;
            }
            this.minAlpha = min;
            this.whitening = whitening;
            return true;
        }
    }
}
