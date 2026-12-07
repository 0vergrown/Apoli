package dev.overgrown.apoli.client.retexture;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.power.builtin.ReplaceTexturePower;
import dev.overgrown.apoli.data.TextureKey;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import net.minecraft.Util;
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
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

final class Retexture {
    static final int MAX_SWAPS = 64;
    static final int CACHE_LIMIT = 4096;
    private static volatile boolean warnedMax;

    record Swap(TextureKey key, ReplaceTexturePower.Target target, ReplaceTexturePower.Rule rule, boolean overlay, boolean seeThrough) {}

    record Hit(ResourceLocation to, boolean overlay, boolean seeThrough) {}

    static final Retexture EMPTY = new Retexture(null, List.of());

    @Nullable final Entity holder;
    final List<ReplaceTexturePower.Config> configs;
    final Swap[] swaps;
    final long blockSwaps;
    final long blockConditional;
    final long itemSwaps;
    final long plainSwaps;
    final long contextSwaps;
    final List<Swap> blockSwapList;

    private final Map<ResourceLocation, ResourceLocation> plainCache = new ConcurrentHashMap<>();
    private final Map<Object, Long> missedAt = new ConcurrentHashMap<>();

    int maskGeneration = -1;
    long lastMask;
    final Map<TextureAtlasSprite, TextureAtlasSprite> plainSprites = new HashMap<>();
    boolean pendingAtlas;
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
                for (ReplaceTexturePower.Swap s : rule.swaps()) list.add(new Swap(s.key(), s.target(), rule, cfg.overlay(), cfg.seeThrough()));
            }
        }
        if (list.size() > MAX_SWAPS) {
            if (!warnedMax) Apoli.LOGGER.warn("[Apoli] apoli:replace_texture: {} swaps are active at once; only the first {} are used.", list.size(), MAX_SWAPS);
            warnedMax = true;
            list = list.subList(0, MAX_SWAPS);
        }
        swaps = list.toArray(Swap[]::new);
        long block = 0, blockCond = 0, item = 0, plain = 0, context = 0;
        for (int i = 0; i < swaps.length; i++) {
            ReplaceTexturePower.Rule r = swaps[i].rule;
            long bit = 1L << i;
            boolean noItem = r.itemCondition().isEmpty(), noBlock = r.blockCondition().isEmpty(), noBi = r.bientityCondition().isEmpty();
            if (noItem && noBi) block |= bit;
            if (noItem && noBi && !noBlock) blockCond |= bit;
            if (noBlock) item |= bit;
            if (r.unconditional() && swaps[i].key.byTexture()) plain |= bit;
            if (!r.unconditional() && swaps[i].key.byTexture()) context |= bit;
        }
        blockSwaps = block;
        blockConditional = blockCond;
        itemSwaps = item;
        plainSwaps = plain;
        contextSwaps = context;
        List<Swap> forBlocks = new ArrayList<>();
        for (int i = 0; i < swaps.length; i++) if ((block & (1L << i)) != 0) forBlocks.add(swaps[i]);
        blockSwapList = List.copyOf(forBlocks);
    }

    boolean isEmpty() {
        return swaps.length == 0;
    }

    ResourceLocation plain(ResourceLocation texture) {
        if (plainSwaps == 0) return texture;
        ResourceLocation cached = plainCache.get(texture);
        if (cached != null) return cached;
        if (recentlyMissed(texture)) return texture;
        String path = texture.getPath();
        ResourceLocation out = !path.startsWith("textures/") || path.startsWith("textures/atlas/")
            ? null : byTexture(TextureKey.shorten(texture), plainSwaps, true);
        if (out == MISSING) {
            missedAt.put(texture, Util.getMillis());
            return texture;
        }
        if (out == null) out = texture;
        plainCache.put(texture, out);
        return out;
    }

    private static final ResourceLocation MISSING = Apoli.id("missing_replacement");

    private boolean recentlyMissed(Object key) {
        Long at = missedAt.get(key);
        return at != null && Util.getMillis() - at < 1000;
    }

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

    @Nullable
    ResourceLocation standalone(ResourceLocation texture, long mask) {
        if (mask == 0) return null;
        TextureMask key = new TextureMask(texture, mask);
        ResourceLocation cached = standaloneCache.get(key);
        if (cached != null) return cached == UNCHANGED ? null : cached;
        if (recentlyMissed(key)) return null;
        String path = texture.getPath();
        ResourceLocation out = !path.startsWith("textures/") || path.startsWith("textures/atlas/")
            ? null : byTexture(TextureKey.shorten(texture), mask, true);
        if (out == MISSING) {
            missedAt.put(key, Util.getMillis());
            return null;
        }
        if (standaloneCache.size() > CACHE_LIMIT) standaloneCache.clear();
        standaloneCache.put(key, out == null ? UNCHANGED : out);
        return out;
    }

    private record TextureMask(ResourceLocation texture, long mask) {}

    private final Map<TextureMask, ResourceLocation> standaloneCache = new ConcurrentHashMap<>();

    private static final ResourceLocation UNCHANGED = Apoli.id("unchanged");
    private final Map<TextureMask, ResourceLocation> atlasCache = new ConcurrentHashMap<>();

    @Nullable
    ResourceLocation inAtlas(ResourceLocation texture, long mask) {
        if (mask == 0) return null;
        TextureMask key = new TextureMask(texture, mask);
        ResourceLocation out = atlasCache.get(key);
        if (out == null) {
            ResourceLocation r = byTexture(texture, mask, false);
            out = r == null ? UNCHANGED : r;
            if (atlasCache.size() > CACHE_LIMIT) atlasCache.clear();
            atlasCache.put(key, out);
        }
        return out == UNCHANGED ? null : out;
    }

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

    @Nullable
    Hit sprite(ResourceLocation sprite, @Nullable Item item, @Nullable BlockState state, long mask) {
        for (int i = 0; i < swaps.length; i++) {
            if ((mask & (1L << i)) == 0) continue;
            Swap s = swaps[i];
            if (s.key.byTexture()) {
                if (!s.target.isSingle()) continue;
                ResourceLocation out = s.key.replace(sprite, s.target);
                if (out != null) return new Hit(out, s.overlay, s.seeThrough);
                continue;
            }
            boolean named = item != null ? s.key.names(item) : state != null && s.key.names(state);
            if (!named) continue;
            if (s.target.single().isPresent()) return new Hit(s.target.single().get(), s.overlay, s.seeThrough);
            Map<String, Set<ResourceLocation>> names = item != null ? ModelTextures.of(item) : ModelTextures.of(state.getBlock());
            for (Map.Entry<String, ResourceLocation> e : s.target.byName().entrySet()) {
                Set<ResourceLocation> used = names.get(e.getKey());
                if (used != null && used.contains(sprite)) return new Hit(e.getValue(), s.overlay, s.seeThrough);
            }
        }
        return null;
    }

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
        Object owner = item != null ? item : state;
        if (owner != null) {
            for (int i = 0; i < swaps.length; i++) {
                if ((mask & (1L << i)) != 0 && !swaps[i].key.byTexture()) {
                    OwnerMask key = new OwnerMask(owner, mask);
                    Remap known = remapsByOwner.get(key);
                    return known != null ? known : remapsByOwner.computeIfAbsent(key, k -> new Remap(this, item, state, mask));
                }
            }
        }
        Remap known = remaps.get(mask);
        return known != null ? known : remaps.computeIfAbsent(mask, k -> new Remap(this, null, null, mask));
    }

    private record OwnerMask(Object owner, long mask) {}

    private final Map<OwnerMask, Remap> remapsByOwner = new ConcurrentHashMap<>();

    BakedModel block(BlockState state, BakedModel model) {
        if (blockSwaps == 0) return model;
        BakedModel known = blockModels.get(state);
        if (known != null) return known;
        return blockModels.computeIfAbsent(state, s -> {
            long relevant = relevant(model, null, state, blockSwaps);
            if (relevant == 0) return model;
            long conditional = relevant & blockConditional;
            return conditional == 0
                ? new RetexturedModel(model, remap(null, state, relevant))
                : new ConditionalBlockModel(model, this, state, relevant & ~conditional, conditional);
        });
    }

    private final Map<BlockState, Boolean> seeThroughStates = new ConcurrentHashMap<>();

    boolean seeThrough(BlockState state) {
        if (!maySeeThrough()) return false;
        Boolean known = seeThroughStates.get(state);
        if (known != null) return known;
        BakedModel model = block(state, rawModel(state));
        boolean out = model instanceof RetexturedModel r ? r.maySeeThrough(state)
            : model instanceof ConditionalBlockModel c && c.maySeeThrough();
        seeThroughStates.put(state, out);
        return out;
    }

    private volatile int maySeeThrough = -1;

    boolean maySeeThrough() {
        int known = maySeeThrough;
        if (known >= 0) return known == 1;
        boolean any = false;
        for (int i = 0; i < swaps.length && !any; i++) {
            Swap s = swaps[i];
            if ((blockSwaps & (1L << i)) == 0 || s.overlay || !s.seeThrough) continue;
            if (s.target.template().isPresent()) any = true;
            else if (s.target.single().isPresent()) any = clear(s.target.single().get());
            else for (ResourceLocation to : s.target.byName().values()) any |= clear(to);
        }
        maySeeThrough = any ? 1 : 0;
        return any;
    }

    private static boolean clear(ResourceLocation texture) {
        TextureAtlas atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        TextureAtlasSprite sprite = atlas.getSprite(texture);
        return !sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) && SeeThrough.hasClearPixels(sprite);
    }

    boolean changes(BlockState state) {
        if (blockSwaps == 0) return false;
        BakedModel raw = rawModel(state);
        return block(state, raw) != raw;
    }

    static BakedModel rawModel(BlockState state) {
        return Minecraft.getInstance().getModelManager().getModel(BlockModelShaper.stateToModelLocation(state));
    }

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
            if (ctx == null) ctx = new BlockCtx(pos.immutable(), state, level, holder);
            try {
                if (cond.get().test(ctx)) out |= bit;
            } catch (RuntimeException e) {
                RetextureClient.warnCondition(e);
            }
        }
        return out;
    }

    BakedModel item(BakedModel model, ItemStack stack, @Nullable LivingEntity carrier, @Nullable Level level) {
        if (itemSwaps == 0) return model;
        Item item = stack.getItem();
        ModelKey staticKey = new ModelKey(model, item);
        Long knownRelevant = itemStatic.get(staticKey);
        long relevant;
        if (knownRelevant != null) {
            relevant = knownRelevant;
        } else {
            relevant = relevant(model, item, null, itemSwaps);
            if (itemStatic.size() > CACHE_LIMIT) itemStatic.clear();
            itemStatic.put(staticKey, relevant);
        }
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
        ModelKey key = new ModelKey(model, new OwnerMask(item, mask));
        BakedModel known = itemModels.get(key);
        if (known != null) return known;
        if (itemModels.size() > CACHE_LIMIT) itemModels.clear();
        BakedModel out = new RetexturedModel(model, remap(item, null, mask));
        itemModels.put(key, out);
        return out;
    }

    static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    static Set<ResourceLocation> spritesOf(BakedModel model, @Nullable BlockState state) {
        Set<ResourceLocation> out = new HashSet<>();
        try {
            for (BakedQuad q : sampleQuads(model, state)) out.add(q.getSprite().contents().name());
            out.add(model.getParticleIcon(ModelData.EMPTY).contents().name());
        } catch (RuntimeException ignored) {
        }
        return out;
    }

    static List<BakedQuad> sampleQuads(BakedModel model, @Nullable BlockState state) {
        List<BakedQuad> out = new ArrayList<>();
        Set<BakedQuad> seen = new HashSet<>();
        RandomSource random = RandomSource.create(42L);
        for (int seed = 0; seed < 16; seed++) {
            boolean added = false;
            for (Direction side : SIDES) {
                random.setSeed(42L + seed);
                for (BakedQuad q : model.getQuads(state, side, random, ModelData.EMPTY, null)) {
                    if (seen.add(q)) {
                        out.add(q);
                        added = true;
                    }
                }
            }
            if (seed == 1 && !added) break;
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
