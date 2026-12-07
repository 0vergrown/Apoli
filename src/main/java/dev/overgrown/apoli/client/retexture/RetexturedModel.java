package dev.overgrown.apoli.client.retexture;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A model drawn with one fixed set of swaps. */
final class RetexturedModel extends BakedModelWrapper<BakedModel> {
    private final Remap remap;
    /** Worked out the first time a placed block asks; items never do. */
    @Nullable private volatile SeeThrough seeThrough;

    RetexturedModel(BakedModel original, Remap remap) {
        super(original);
        this.remap = remap;
    }

    private SeeThrough seeThrough(@Nullable BlockState state) {
        if (state == null) return SeeThrough.NO;
        SeeThrough s = seeThrough;
        if (s == null) seeThrough = s = SeeThrough.of(originalModel, state, remap);
        return s;
    }

    boolean maySeeThrough(BlockState state) {
        return seeThrough(state).seeThrough();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return seeThrough(state).layers(originalModel.getRenderTypes(state, rand, data));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return remap.quads(originalModel.getQuads(state, side, rand));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        return remap.quads(seeThrough(state).quads(originalModel, state, side, rand, data, renderType));
    }

    @Override
    @SuppressWarnings("deprecation")
    public TextureAtlasSprite getParticleIcon() {
        return remap.sprite(originalModel.getParticleIcon());
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return remap.sprite(originalModel.getParticleIcon(data));
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack poseStack, boolean leftHand) {
        BakedModel out = originalModel.applyTransform(context, poseStack, leftHand);
        return out == originalModel ? this : new RetexturedModel(out, remap);
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        List<BakedModel> passes = originalModel.getRenderPasses(stack, fabulous);
        if (passes.size() == 1 && passes.get(0) == originalModel) return List.of(this);
        List<BakedModel> out = new ArrayList<>(passes.size());
        for (BakedModel pass : passes) out.add(pass == originalModel ? this : new RetexturedModel(pass, remap));
        return out;
    }
}
