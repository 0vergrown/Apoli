package dev.overgrown.apoli.client.retexture;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A placed block whose swaps have block conditions. The conditions are checked once per position while its chunk is
 * built (the same moment vanilla asks the model for its data), and the passing swaps ride along in the model data to
 * the quads. Sodium asks the model the same way.
 */
final class ConditionalBlockModel extends BakedModelWrapper<BakedModel> {
    static final ModelProperty<Long> MASK = new ModelProperty<>();

    private final Retexture owner;
    private final BlockState state;
    private final long always;
    private final long conditional;
    private final Map<Long, SeeThrough> seeThrough = new ConcurrentHashMap<>();

    ConditionalBlockModel(BakedModel original, Retexture owner, BlockState state, long always, long conditional) {
        super(original);
        this.owner = owner;
        this.state = state;
        this.always = always;
        this.conditional = conditional;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = originalModel.getModelData(level, pos, state, data);
        long mask = always | owner.passing(state, pos, conditional);
        return base.derive().with(MASK, mask).build();
    }

    private long mask(@Nullable ModelData data) {
        Long mask = data == null ? null : data.get(MASK);
        return mask == null ? always : mask;
    }

    private SeeThrough seeThrough(long mask) {
        if (mask == 0) return SeeThrough.NO;
        SeeThrough known = seeThrough.get(mask);
        return known != null ? known : seeThrough.computeIfAbsent(mask, m -> SeeThrough.of(originalModel, state, remap(m)));
    }

    private record LastRemap(long mask, Remap remap) {}

    /** The last set of swaps drawn; neighboring blocks mostly pass the same conditions, so this is nearly always a hit. */
    @Nullable private volatile LastRemap lastRemap;

    private Remap remap(long mask) {
        LastRemap last = lastRemap;
        if (last != null && last.mask == mask) return last.remap;
        Remap remap = owner.remap(null, state, mask);
        lastRemap = new LastRemap(mask, remap);
        return remap;
    }

    /** Whether some position could draw this block see-through; neighbors then keep the faces behind it. */
    boolean maySeeThrough() {
        return seeThrough(always | conditional).seeThrough();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return seeThrough(mask(data)).layers(originalModel.getRenderTypes(state, rand, data));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType renderType) {
        long mask = mask(data);
        List<BakedQuad> quads = seeThrough(mask).quads(originalModel, state, side, rand, data, renderType);
        return mask == 0 ? quads : remap(mask).quads(quads);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        List<BakedQuad> quads = originalModel.getQuads(state, side, rand);
        return always == 0 ? quads : remap(always).quads(quads);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        TextureAtlasSprite sprite = originalModel.getParticleIcon(data);
        long mask = mask(data);
        return mask == 0 ? sprite : remap(mask).sprite(sprite);
    }
}
