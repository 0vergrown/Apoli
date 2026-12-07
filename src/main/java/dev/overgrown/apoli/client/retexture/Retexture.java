package dev.overgrown.apoli.client.retexture;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.power.builtin.ReplaceTexturePower;
import dev.overgrown.apoli.data.TextureKey;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The texture swaps of one entity's apoli:replace_texture powers, flattened in priority order. Each swap has a bit in a
 * mask, so a model can be retextured once for every set of swaps that apply to it and reused.
 */
final class Retexture {
    static final int MAX_SWAPS = 64;

    record Swap(TextureKey key, ReplaceTexturePower.Target target, ReplaceTexturePower.Rule rule, boolean overlay) {}

    /** What a sprite becomes, and whether it's drawn over the old one rather than in its place. */
    record Hit(ResourceLocation to, boolean overlay) {}

    static final Retexture EMPTY = new Retexture(null, List.of());

    @Nullable final Entity holder;
    final List<ReplaceTexturePower.Config> configs;
    final Swap[] swaps;
    /** Swaps a placed block can use: no condition or a block condition. */
    final long blockSwaps;
    /** Swaps that need a block condition. */
    final long blockConditional;
    /** Swaps for items: no condition, an item condition or a bi-entity condition. */
    final long itemSwaps;
    /** Swaps by texture for entity textures: no condition or a bi-entity condition. */
    final long entitySwaps;
    /** Swaps by texture with no condition, for textures drawn with no item, block or entity known. */
    final long plainSwaps;
    /** Swaps by texture with a condition, for textures drawn while an entity, item or block entity is known. */
    final long contextSwaps;
    /** The swaps placed blocks can use; when these stay the same, no chunk has to be rebuilt. */
    final List<Swap> blockSwapList;

    private final Map<ResourceLocation, ResourceLocation> plainCache = new ConcurrentHashMap<>();
    private final Map<Object, BakedModel> blockModels = new ConcurrentHashMap<>();
    private final Map<ModelKey, BakedModel> itemModels = new ConcurrentHashMap<>();
    private final Map<ModelKey, Long> itemStatic = new ConcurrentHashMap<>();
    private final Map<Long, Remap> remaps = new ConcurrentHashMap<>();

    private record ModelKey(BakedModel model, Object owner) {}

    Retexture(@Nullable Entity holder, List<ReplaceTexturePower.Config> configs) {
        this.holder = holder;
        this.configs = configs;
        List<Swap> list = new ArrayList<>();
        for (ReplaceTexturePower.Config cfg : configs) {
            for (ReplaceTexturePower.Rule rule : cfg.rules()) {
                for (ReplaceTexturePower.Swap s : rule.swaps()) list.add(new Swap(s.key(), s.target(), rule, cfg.overlay()));
            }
        }
        if (list.size() > MAX_SWAPS) {
            Apoli.LOGGER.warn("[Apoli] apoli:replace_texture: {} swaps are active at once; only the first {} are used.", list.size(), MAX_SWAPS);
            list = list.subList(0, MAX_SWAPS);
        }
        swaps = list.toArray(Swap[]::new);
        long block = 0, blockCond = 0, item = 0, entity = 0, plain = 0, context = 0;
        for (int i = 0; i < swaps.length; i++) {
            ReplaceTexturePower.Rule r = swaps[i].rule;
            long bit = 1L << i;
            boolean noItem = r.itemCondition().isEmpty(), noBlock = r.blockCondition().isEmpty(), noBi = r.bientityCondition().isEmpty();
            if (noItem && noBi) block |= bit;
            if (noItem && noBi && !noBlock) blockCond |= bit;
            if (noBlock) item |= bit;
            if (noItem && noBlock && swaps[i].key.byTexture()) entity |= bit;
            if (r.unconditional() && swaps[i].key.byTexture()) plain |= bit;
            if (!r.unconditional() && swaps[i].key.byTexture()) context |= bit;
        }
        blockSwaps = block;
        blockConditional = blockCond;
        itemSwaps = item;
        entitySwaps = entity;
        plainSwaps = plain;
        contextSwaps = context;
        List<Swap> forBlocks = new ArrayList<>();
        for (int i = 0; i < swaps.length; i++) if ((block & (1L << i)) != 0) forBlocks.add(swaps[i]);
        blockSwapList = List.copyOf(forBlocks);
    }

    boolean isEmpty() {
        return swaps.length == 0;
    }

    // ---- textures drawn by id (entities, sky, GUI, armor) ----

    /** A standalone texture with only the condition-free swaps, for the moment it's bound. */
    ResourceLocation plain(ResourceLocation texture) {
        if (plainSwaps == 0) return texture;
        ResourceLocation cached = plainCache.get(texture);
        if (cached != null) return cached;
        String path = texture.getPath();
        ResourceLocation out = !path.startsWith("textures/") || path.startsWith("textures/atlas/")
            ? null : byTexture(TextureKey.shorten(texture), plainSwaps, true);
        // A replacement that hasn't arrived yet (data pack textures come after joining) is looked up again later.
        if (out == MISSING) return texture;
        if (out == null) out = texture;
        plainCache.put(texture, out);
        return out;
    }

    private static final ResourceLocation MISSING = Apoli.id("missing_replacement");

    /**
     * The swaps by texture that apply to something drawn for this entity, item or block entity: the ones without a
     * condition, and the ones whose conditions all pass for what's known. A condition about something that isn't known
     * (an item condition while drawing a zombie) doesn't pass.
     */
    long contextMask(@Nullable Entity entity, @Nullable ItemStack stack, @Nullable BlockState state, @Nullable BlockPos pos) {
        long mask = plainSwaps;
        if (contextSwaps == 0) return mask;
        Level level = Minecraft.getInstance().level;
        for (int i = 0; i < swaps.length; i++) {
            long bit = 1L << i;
            if ((contextSwaps & bit) == 0) continue;
            ReplaceTexturePower.Rule rule = swaps[i].rule;
            boolean pass;
            try {
                pass = (rule.itemCondition().isEmpty() || stack != null && level != null
                        && rule.itemCondition().get().test(new ItemCtx(stack, level, entity instanceof LivingEntity l ? l : null)))
                    && (rule.blockCondition().isEmpty() || state != null && pos != null && passing(state, pos, bit) != 0)
                    && (rule.bientityCondition().isEmpty() || entity != null && holder != null
                        && rule.bientityCondition().get().test(BiEntityCtx.of(holder, entity, entity.level())));
            } catch (RuntimeException e) {
                RetextureClient.warnCondition(e);
                pass = false;
            }
            if (pass) mask |= bit;
        }
        return mask;
    }

    /** A standalone texture (full path) drawn with the swaps in mask: the replacement's full path, or null. */
    @Nullable
    ResourceLocation standalone(ResourceLocation texture, long mask) {
        if (mask == 0) return null;
        ResourceLocation out = byTexture(TextureKey.shorten(texture), mask, true);
        return out == MISSING ? null : out;
    }

    private record TextureMask(ResourceLocation texture, long mask) {}

    private static final ResourceLocation UNCHANGED = Apoli.id("unchanged");
    private final Map<TextureMask, ResourceLocation> atlasCache = new ConcurrentHashMap<>();

    /** A sprite of an atlas, as a texture id ("entity/chest/normal"), under the swaps in mask; null when unchanged. */
    @Nullable
    ResourceLocation inAtlas(ResourceLocation texture, long mask) {
        if (mask == 0) return null;
        ResourceLocation out = atlasCache.computeIfAbsent(new TextureMask(texture, mask), k -> {
            ResourceLocation r = byTexture(texture, mask, false);
            return r == null ? UNCHANGED : r;
        });
        return out == UNCHANGED ? null : out;
    }

    /**
     * The full path of the replacement for a standalone texture; null when no swap matches, MISSING when it isn't there.
     * Overlays are left out: these textures are drawn once, so there's nothing to draw the overlay on top of.
     */
    @Nullable
    private ResourceLocation byTexture(ResourceLocation texture, long mask, boolean standalone) {
        boolean missing = false;
        for (int i = 0; i < swaps.length; i++) {
            if ((mask & (1L << i)) == 0 || !swaps[i].key.byTexture() || swaps[i].overlay) continue;
            if (!swaps[i].target.isSingle()) continue;
            ResourceLocation out = swaps[i].key.replace(texture, swaps[i].target);
            if (out == null) continue;
            if (standalone) {
                ResourceLocation full = TextureKey.fullPath(out);
                if (RetextureClient.exists(full)) return full;
                RetextureClient.warnMissing(full);
                missing = true;
                continue;
            }
            return out;
        }
        return missing ? MISSING : null;
    }

    // ---- block and item models ----

    /** What a sprite becomes under the swaps in mask, for this item or block; null when unchanged. */
    @Nullable
    Hit sprite(ResourceLocation sprite, @Nullable Item item, @Nullable BlockState state, long mask) {
        for (int i = 0; i < swaps.length; i++) {
            if ((mask & (1L << i)) == 0) continue;
            Swap s = swaps[i];
            if (s.key.byTexture()) {
                if (!s.target.isSingle()) continue;
                ResourceLocation out = s.key.replace(sprite, s.target);
                if (out != null) return new Hit(out, s.overlay);
                continue;
            }
            boolean named = item != null ? s.key.names(item) : state != null && s.key.names(state);
            if (!named) continue;
            if (s.target.single().isPresent()) return new Hit(s.target.single().get(), s.overlay);
            Map<String, ResourceLocation> names = item != null ? ModelTextures.of(item) : ModelTextures.of(state.getBlock());
            for (Map.Entry<String, ResourceLocation> e : s.target.byName().entrySet()) {
                if (sprite.equals(names.get(e.getKey()))) return new Hit(e.getValue(), s.overlay);
            }
        }
        return null;
    }

    /** The swaps in mask that change at least one of the model's textures. */
    long relevant(BakedModel model, @Nullable Item item, @Nullable BlockState state, long mask) {
        if (mask == 0) return 0;
        Set<ResourceLocation> sprites = spritesOf(model, state);
        long out = 0;
        for (int i = 0; i < swaps.length; i++) {
            long bit = 1L << i;
            if ((mask & bit) == 0) continue;
            for (ResourceLocation sprite : sprites) {
                if (sprite(sprite, item, state, bit) != null) {
                    out |= bit;
                    break;
                }
            }
        }
        return out;
    }

    Remap remap(@Nullable Item item, @Nullable BlockState state, long mask) {
        // Swaps keyed by an item or block resolve differently per owner, so those are kept per owner.
        Object owner = item != null ? item : state;
        if (owner != null) {
            for (int i = 0; i < swaps.length; i++) {
                if ((mask & (1L << i)) != 0 && !swaps[i].key.byTexture()) {
                    return remapsByOwner.computeIfAbsent(new OwnerMask(owner, mask), k -> new Remap(this, item, state, mask));
                }
            }
        }
        return remaps.computeIfAbsent(mask, k -> new Remap(this, null, null, mask));
    }

    private record OwnerMask(Object owner, long mask) {}

    private final Map<OwnerMask, Remap> remapsByOwner = new ConcurrentHashMap<>();

    /** A placed block's model, retextured for this holder's swaps; the same model when none apply. */
    BakedModel block(BlockState state, BakedModel model) {
        if (blockSwaps == 0) return model;
        return blockModels.computeIfAbsent(state, s -> {
            long relevant = relevant(model, null, state, blockSwaps);
            if (relevant == 0) return model;
            long conditional = relevant & blockConditional;
            return conditional == 0
                ? new RetexturedModel(model, remap(null, state, relevant))
                : new ConditionalBlockModel(model, this, state, relevant & ~conditional, conditional);
        });
    }

    private final Map<BlockState, SeeThrough> seeThroughStates = new ConcurrentHashMap<>();

    /** How this block may be drawn see-through: its chunk layer and its neighbors' faces go by this. */
    SeeThrough seeThroughOf(BlockState state) {
        SeeThrough known = seeThroughStates.get(state);
        if (known != null) return known;
        BakedModel model = block(state, rawModel(state));
        SeeThrough out = model instanceof RetexturedModel r ? r.seeThrough(state)
            : model instanceof ConditionalBlockModel c ? c.seeThrough() : SeeThrough.NO;
        seeThroughStates.put(state, out);
        return out;
    }

    /** Whether this block may be drawn see-through, so the faces of blocks behind it have to stay. */
    boolean seeThrough(BlockState state) {
        return seeThroughOf(state).seeThrough();
    }

    /** Whether these swaps change how this block is drawn. */
    boolean changes(BlockState state) {
        if (blockSwaps == 0) return false;
        BakedModel raw = rawModel(state);
        return block(state, raw) != raw;
    }

    /** The block's own model, not the one the model shaper hands out with the swaps in. */
    static BakedModel rawModel(BlockState state) {
        return Minecraft.getInstance().getModelManager().getModel(BlockModelShaper.stateToModelLocation(state));
    }

    /** Which of the block-conditioned swaps in mask pass at this position. */
    long passing(BlockState state, BlockPos pos, long mask) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return 0;
        long out = 0;
        BlockCtx ctx = null;
        for (int i = 0; i < swaps.length; i++) {
            long bit = 1L << i;
            if ((mask & bit) == 0) continue;
            var cond = swaps[i].rule.blockCondition();
            if (cond.isEmpty()) continue;
            if (ctx == null) ctx = new BlockCtx(pos.immutable(), state, level, null, null);
            try {
                if (cond.get().test(ctx)) out |= bit;
            } catch (RuntimeException e) {
                RetextureClient.warnCondition(e);
            }
        }
        return out;
    }

    /** An item's model as drawn for this holder, or the same model when no swap applies. */
    BakedModel item(BakedModel model, ItemStack stack, @Nullable LivingEntity carrier, @Nullable Level level) {
        if (itemSwaps == 0) return model;
        Item item = stack.getItem();
        long relevant = itemStatic.computeIfAbsent(new ModelKey(model, item), k -> relevant(model, item, null, itemSwaps));
        if (relevant == 0) return model;
        long mask = relevant;
        for (int i = 0; i < swaps.length; i++) {
            long bit = 1L << i;
            if ((relevant & bit) == 0) continue;
            ReplaceTexturePower.Rule rule = swaps[i].rule;
            boolean pass = true;
            try {
                if (rule.itemCondition().isPresent()) {
                    Level lvl = level != null ? level : Minecraft.getInstance().level;
                    pass = lvl != null && rule.itemCondition().get().test(new ItemCtx(stack, lvl, carrier));
                }
                if (pass && rule.bientityCondition().isPresent()) {
                    pass = holder != null && carrier != null
                        && rule.bientityCondition().get().test(BiEntityCtx.of(holder, carrier, carrier.level()));
                }
            } catch (RuntimeException e) {
                RetextureClient.warnCondition(e);
                pass = false;
            }
            if (!pass) mask &= ~bit;
        }
        if (mask == 0) return model;
        final long m = mask;
        return itemModels.computeIfAbsent(new ModelKey(model, new OwnerMask(item, m)), k -> new RetexturedModel(model, remap(item, null, m)));
    }

    // ---- helpers ----

    static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    static Set<ResourceLocation> spritesOf(BakedModel model, @Nullable BlockState state) {
        Set<ResourceLocation> out = new HashSet<>();
        RandomSource random = RandomSource.create(42L);
        try {
            for (Direction side : SIDES) {
                random.setSeed(42L);
                for (BakedQuad q : model.getQuads(state, side, random)) out.add(q.getSprite().contents().name());
            }
            out.add(model.getParticleIcon().contents().name());
        } catch (RuntimeException ignored) {
            // A model that can't be asked without a world: leave it alone.
        }
        return out;
    }

    @Nullable
    static TextureAtlasSprite atlasSprite(ResourceLocation id) {
        TextureAtlas atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        TextureAtlasSprite sprite = atlas.getSprite(id);
        if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
            RetextureClient.warnMissing(id);
            return null;
        }
        return sprite;
    }
}
