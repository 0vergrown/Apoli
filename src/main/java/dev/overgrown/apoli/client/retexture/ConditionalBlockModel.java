package dev.overgrown.apoli.client.retexture;

import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * A placed block whose swaps have block conditions. The renderer hands the model its position while the chunk is
 * built, so the conditions are checked once per position there and the block is drawn with the swaps that pass.
 * Renderers that skip the Fabric renderer API (Sodium without Indium) only use the swaps without a condition.
 */
final class ConditionalBlockModel implements BakedModel {
    private final BakedModel original;
    private final Retexture owner;
    private final BlockState state;
    private final long always;
    private final long conditional;
    private final Map<Long, BakedModel> byMask = new ConcurrentHashMap<>();

    ConditionalBlockModel(BakedModel original, Retexture owner, BlockState state, long always, long conditional) {
        this.original = original;
        this.owner = owner;
        this.state = state;
        this.always = always;
        this.conditional = conditional;
    }

    private BakedModel withSwaps(long mask) {
        if (mask == 0) return original;
        BakedModel known = byMask.get(mask);
        return known != null ? known : byMask.computeIfAbsent(mask, m -> new RetexturedModel(original, owner.remap(null, state, m)));
    }

    /** What some position could draw this block as; its layer and its neighbors' faces go by this. */
    SeeThrough seeThrough() {
        return withSwaps(always | conditional) instanceof RetexturedModel r ? r.seeThrough(state) : SeeThrough.NO;
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) {
        withSwaps(always | owner.passing(state, pos, conditional)).emitBlockQuads(level, state, pos, random, context);
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        withSwaps(always).emitItemQuads(stack, random, context);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return withSwaps(always).getQuads(state, side, rand);
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return withSwaps(always).getParticleIcon();
    }

    @Override
    public boolean useAmbientOcclusion() {
        return original.useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return original.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return original.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return original.isCustomRenderer();
    }

    @Override
    public ItemTransforms getTransforms() {
        return original.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return original.getOverrides();
    }
}
