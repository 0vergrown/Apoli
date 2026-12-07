package dev.overgrown.apoli.client.retexture;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.power.builtin.ReplaceTexturePower;
import dev.overgrown.apoli.packassets.client.ClientPackTextures;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerTypeGate;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourceReloadListenerKeys;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Client side of apoli:replace_texture. The local player's "seen_by": "holder" powers decide how everything looks to
 * them; any entity's "seen_by": "everyone" powers (the local player's too) decide how its own body and the items it
 * carries look. The render hooks call in
 * here and get the original back whenever nothing applies.
 */
public final class RetextureClient {
    private RetextureClient() {}

    private static final PowerTypeGate IN_USE = new PowerTypeGate(ReplaceTexturePower.CANONICAL);
    private static volatile Retexture local = Retexture.EMPTY;
    private static final Map<Entity, Others> OTHERS = new WeakHashMap<>();
    private static final Map<ResourceLocation, Boolean> EXISTS = new ConcurrentHashMap<>();
    /** When a texture was last found missing; data pack textures can still arrive, so it's looked for again later. */
    private static final Map<ResourceLocation, Long> MISSES = new ConcurrentHashMap<>();
    /** The last few swap sets of the local player, so a power whose condition flips back and forth keeps its models. */
    private static final List<Retexture> RECENT = new ArrayList<>();
    private static final int RECENT_SIZE = 4;
    private static WeakReference<ClientLevel> othersLevel = new WeakReference<>(null);
    private static final Set<ResourceLocation> WARNED = ConcurrentHashMap.newKeySet();
    private static volatile boolean warnedCondition;

    private record Others(long tick, Retexture retexture) {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> clear());
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return ReplaceTexturePower.CANONICAL;
            }

            @Override
            public Collection<ResourceLocation> getFabricDependencies() {
                return List.of(ResourceReloadListenerKeys.MODELS);
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                reloaded();
            }
        });
    }

    private static void clear() {
        local = Retexture.EMPTY;
        OTHERS.clear();
        RECENT.clear();
        EXISTS.clear();
        MISSES.clear();
    }

    private static void reloaded() {
        ModelTextures.clear();
        SeeThrough.clear();
        EXISTS.clear();
        MISSES.clear();
        OTHERS.clear();
        RECENT.clear();
        Retexture old = local;
        if (!old.isEmpty()) local = new Retexture(old.holder, old.configs);
    }

    private static List<ReplaceTexturePower.Config> configs(Entity entity, ReplaceTexturePower.SeenBy seenBy) {
        List<ReplaceTexturePower.Config> out = new ArrayList<>(2);
        PowerLookup.collect(entity, ReplaceTexturePower.CANONICAL, ReplaceTexturePower.Config.class, out);
        out.removeIf(cfg -> cfg.seenBy() != seenBy);
        if (out.size() > 1) out.sort(Comparator.comparingInt(ReplaceTexturePower.Config::priority).reversed());
        return out;
    }

    private static boolean same(List<ReplaceTexturePower.Config> a, List<ReplaceTexturePower.Config> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i) != b.get(i)) return false;
        return true;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Retexture old = local;
        pruneOthers(mc.level);
        List<ReplaceTexturePower.Config> configs = player == null || !IN_USE.inUse() ? List.of()
            : configs(player, ReplaceTexturePower.SeenBy.HOLDER);
        if (old.holder == player && same(old.configs, configs)) return;
        Retexture next = configs.isEmpty() ? Retexture.EMPTY : recent(player, configs);
        local = next;
        if (mc.levelRenderer != null && mc.level != null && !old.blockSwapList.equals(next.blockSwapList)) redraw(mc, old, next);
    }

    private static Retexture recent(LocalPlayer player, List<ReplaceTexturePower.Config> configs) {
        for (int i = 0; i < RECENT.size(); i++) {
            Retexture r = RECENT.get(i);
            if (r.holder == player && same(r.configs, configs)) {
                RECENT.remove(i);
                RECENT.add(0, r);
                return r;
            }
        }
        Retexture r = new Retexture(player, configs);
        RECENT.add(0, r);
        if (RECENT.size() > RECENT_SIZE) RECENT.remove(RECENT.size() - 1);
        return r;
    }

    /**
     * Other entities' swaps are kept while they're around. Each one holds its entity, so they're dropped when the
     * entity leaves or the world changes, or they'd keep the entity (and its old world) in memory.
     */
    private static void pruneOthers(@Nullable ClientLevel level) {
        if (OTHERS.isEmpty()) return;
        if (level != othersLevel.get()) {
            OTHERS.clear();
        } else if (level != null && level.getGameTime() % 100 == 0) {
            OTHERS.values().removeIf(o -> o.retexture.holder == null || o.retexture.holder.isRemoved());
        }
    }

    /**
     * Rebuilds only the chunk sections that hold a block the old or new swaps change. The old meshes stay on screen
     * until the new ones are ready, so nothing flickers. A section with a see-through block also rebuilds its
     * neighbors, whose faces behind it are now drawn or hidden.
     */
    private static void redraw(Minecraft mc, Retexture old, Retexture next) {
        ClientLevel level = mc.level;
        Map<BlockState, Boolean> changed = new HashMap<>();
        Map<BlockState, Boolean> through = new HashMap<>();
        Predicate<BlockState> changes = st -> changed.computeIfAbsent(st, x -> old.changes(x) || next.changes(x));
        Predicate<BlockState> seeThrough = st -> through.computeIfAbsent(st, x -> old.seeThrough(x) || next.seeThrough(x));
        ChunkPos center = mc.gameRenderer.getMainCamera().getEntity() != null
            ? mc.gameRenderer.getMainCamera().getEntity().chunkPosition()
            : mc.player != null ? mc.player.chunkPosition() : ChunkPos.ZERO;
        int range = mc.options.getEffectiveRenderDistance() + 1;
        for (int cx = center.x - range; cx <= center.x + range; cx++) {
            for (int cz = center.z - range; cz <= center.z + range; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section.hasOnlyAir() || !section.getStates().maybeHas(changes)) continue;
                    int sy = level.getSectionYFromSectionIndex(i);
                    if (section.getStates().maybeHas(seeThrough)) mc.levelRenderer.setSectionDirtyWithNeighbors(cx, sy, cz);
                    else mc.levelRenderer.setSectionDirty(cx, sy, cz);
                }
            }
        }
    }

    /** The "seen_by": "everyone" swaps of an entity, for its own body and items, looked up at most once a tick. */
    @Nullable
    private static Retexture others(@Nullable Entity entity) {
        if (entity == null || !IN_USE.inUse()) return null;
        long now = entity.level().getGameTime();
        Others cached = OTHERS.get(entity);
        if (cached != null && cached.tick == now) return cached.retexture.isEmpty() ? null : cached.retexture;
        if (OTHERS.isEmpty()) othersLevel = new WeakReference<>(Minecraft.getInstance().level);
        List<ReplaceTexturePower.Config> configs = configs(entity, ReplaceTexturePower.SeenBy.EVERYONE);
        Retexture r = cached != null && same(cached.retexture.configs, configs) ? cached.retexture
            : configs.isEmpty() ? Retexture.EMPTY : new Retexture(entity, configs);
        OTHERS.put(entity, new Others(now, r));
        return r.isEmpty() ? null : r;
    }

    // ---- called from the render hooks ----

    /** A texture about to be bound by id. Only the local player's swaps without conditions apply here. */
    public static ResourceLocation bound(ResourceLocation texture) {
        Retexture r = local;
        return r.plainSwaps == 0 ? texture : r.plain(texture);
    }

    /**
     * A texture an entity, item or block entity picks for drawing while it's being drawn (its skin, armor, saddle, a
     * chest's model texture). The local player's swaps without a condition are applied when the texture is bound, so
     * here only a swap with a condition wins; applying the others here too would apply them twice (and undo a swap
     * of two textures with each other).
     */
    public static ResourceLocation drawnTexture(ResourceLocation texture) {
        if (!DrawContext.any()) return texture;
        Retexture r = local;
        if (r.contextSwaps != 0) {
            ResourceLocation out = r.standalone(texture, maskFor(r));
            if (out != null) return out.equals(r.plain(texture)) ? texture : out;
        }
        Retexture theirs = others(DrawContext.entity);
        if (theirs != null) {
            ResourceLocation out = theirs.standalone(texture, maskFor(theirs));
            if (out != null) return out;
        }
        return texture;
    }

    /** The swaps whose conditions pass for what's being drawn, worked out once per draw. */
    private static long maskFor(Retexture r) {
        if (r.maskGeneration == DrawContext.generation) return r.lastMask;
        long mask = r.contextMask(DrawContext.entity, DrawContext.stack, DrawContext.state, DrawContext.pos);
        r.lastMask = mask;
        r.maskGeneration = DrawContext.generation;
        return mask;
    }

    /** Atlases whose sprites are named without the folder their textures sit in. */
    private static final Map<ResourceLocation, String> ATLAS_FOLDERS = Map.of(
        TextureAtlas.LOCATION_PARTICLES, "particle/",
        ResourceLocation.withDefaultNamespace("textures/atlas/gui.png"), "gui/sprites/",
        ResourceLocation.withDefaultNamespace("textures/atlas/paintings.png"), "painting/",
        ResourceLocation.withDefaultNamespace("textures/atlas/mob_effects.png"), "mob_effect/",
        ResourceLocation.withDefaultNamespace("textures/atlas/map_decorations.png"), "map/decorations/");

    /**
     * A sprite picked from an atlas while drawing (a chest, sign or banner, a GUI sprite, a painting, a particle).
     * The replacement has to be in the same atlas, since that's the texture the draw call has bound.
     */
    public static TextureAtlasSprite atlasSprite(TextureAtlasSprite sprite) {
        // Off the render thread this is model baking or chunk building, which the model swaps already cover.
        if (!RenderSystem.isOnRenderThread()) return sprite;
        Retexture r = local;
        boolean context = DrawContext.any();
        Retexture theirs = context ? others(DrawContext.entity) : null;
        boolean localPlain = !context || r.contextSwaps == 0;
        if (r.plainSwaps == 0 && localPlain && theirs == null) return sprite;
        if (reloading()) return sprite;
        TextureAtlasSprite out = null;
        if (localPlain) {
            // GUI sprites, chests and so on are asked for every frame; with only condition-free swaps the answer stays.
            TextureAtlasSprite known = r.plainSprites.get(sprite);
            if (known != null) {
                if (known != sprite || theirs == null) return known;
            } else if (r.plainSwaps != 0) {
                out = swapIn(r, sprite, r.plainSwaps);
                if (out != null || !r.pendingAtlas) r.plainSprites.put(sprite, out == null ? sprite : out);
            }
        } else {
            out = swapIn(r, sprite, maskFor(r));
        }
        if (out == null && theirs != null) out = swapIn(theirs, sprite, maskFor(theirs));
        return out == null ? sprite : out;
    }

    /** A particle's sprite; block particles come from block models, which are swapped there. */
    public static TextureAtlasSprite particleSprite(TextureAtlasSprite sprite) {
        return sprite.atlasLocation().equals(TextureAtlas.LOCATION_PARTICLES) ? atlasSprite(sprite) : sprite;
    }

    @Nullable
    private static TextureAtlasSprite swapIn(Retexture r, TextureAtlasSprite sprite, long mask) {
        r.pendingAtlas = false;
        if (mask == 0) return null;
        ResourceLocation name = sprite.contents().name();
        if (name.equals(MissingTextureAtlasSprite.getLocation())) return null;
        ResourceLocation atlas = sprite.atlasLocation();
        String folder = ATLAS_FOLDERS.getOrDefault(atlas, "");
        ResourceLocation texture = folder.isEmpty() ? name : ResourceLocation.fromNamespaceAndPath(name.getNamespace(), folder + name.getPath());
        ResourceLocation to = r.inAtlas(texture, mask);
        if (to == null) return null;
        // A replacement that isn't in the atlas now could be after the next reload, so the caller shouldn't keep a miss.
        r.pendingAtlas = true;
        if (!to.getPath().startsWith(folder)) {
            warnAtlas(to, atlas);
            return null;
        }
        ResourceLocation spriteName = folder.isEmpty() ? to : ResourceLocation.fromNamespaceAndPath(to.getNamespace(), to.getPath().substring(folder.length()));
        if (!(Minecraft.getInstance().getTextureManager().getTexture(atlas, null) instanceof TextureAtlas textureAtlas)) return null;
        TextureAtlasSprite out = textureAtlas.getSprite(spriteName);
        if (out.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
            warnAtlas(to, atlas);
            return null;
        }
        return out;
    }

    /** A placed block's model while its chunk is built. Can run on chunk-building threads. */
    public static BakedModel blockModel(BlockState state, BakedModel model) {
        Retexture r = local;
        return r.blockSwaps == 0 || reloading() ? model : r.block(state, model);
    }

    /**
     * While resources reload, vanilla keeps some sprites for later (water and lava). Those have to be the real ones, or
     * a swap active during the reload would stay on them after the power is gone.
     */
    private static boolean reloading() {
        return Minecraft.getInstance().getOverlay() != null;
    }

    /** A placed block's chunk layer: a solid block that may show clear pixels moves to cutout. Runs on chunk-building threads too. */
    public static RenderType chunkLayer(BlockState state, RenderType layer) {
        Retexture r = local;
        if (r.blockSwaps == 0 || layer != RenderType.solid()) return layer;
        return r.seeThroughOf(state).any() ? RenderType.cutout() : layer;
    }

    /** An item's model wherever it's drawn: hand, inventory, item frame, the ground. */
    public static BakedModel itemModel(BakedModel model, ItemStack stack, @Nullable Level level, @Nullable LivingEntity carrier) {
        if (stack.isEmpty()) return model;
        Retexture r = local;
        if (r.itemSwaps != 0) {
            BakedModel out = r.item(model, stack, carrier, level);
            if (out != model) return out;
        }
        Retexture theirs = others(carrier);
        return theirs == null || theirs.itemSwaps == 0 ? model : theirs.item(model, stack, carrier, level);
    }

    /**
     * Whether a neighbor's face behind the block at pos has to be drawn because that block may be see-through. Faces
     * are culled very often, so the block is only looked up while a power swaps block textures.
     */
    public static boolean seeThroughAt(BlockGetter level, BlockPos pos) {
        Retexture r = local;
        return r.blockSwaps != 0 && r.seeThrough(level.getBlockState(pos));
    }

    /**
     * Whether a block is see-through as drawn in this view. Views of the server's world (its levels, chunks, world
     * generation, pathfinding) never are, since a texture swap only changes what one client draws.
     */
    public static boolean seeThroughIn(BlockGetter view, BlockState state) {
        Retexture r = local;
        if (r.blockSwaps == 0 || !clientView(view)) return false;
        return r.seeThrough(state);
    }

    /**
     * Chunk building hands the renderers a copy of the area (vanilla's region, Sodium's slice). The world itself, its
     * chunks and light engine, and every server-side view are left alone, so light and game logic stay the same.
     */
    private static boolean clientView(BlockGetter view) {
        return !(view instanceof CollisionGetter || view instanceof ChunkAccess || view == EmptyBlockGetter.INSTANCE);
    }

    /**
     * The light of a spot, for the faces drawn around it. A see-through block is still solid to light, so its own
     * spot is dark; the faces seen through it use the brightest light next to it instead.
     */
    public static int lightInside(BlockAndTintGetter level, BlockPos pos, int light) {
        Retexture r = local;
        if (r.blockSwaps == 0 || !r.seeThrough(level.getBlockState(pos))) return light;
        int sky = LightTexture.sky(light), block = LightTexture.block(light);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            p.setWithOffset(pos, d);
            sky = Math.max(sky, level.getBrightness(LightLayer.SKY, p));
            block = Math.max(block, level.getBrightness(LightLayer.BLOCK, p));
        }
        return LightTexture.pack(block, sky);
    }

    // ---- helpers ----

    static boolean exists(ResourceLocation fullPath) {
        Boolean known = EXISTS.get(fullPath);
        if (known != null) return known;
        // Data pack textures can arrive after joining, so a miss is only trusted for a second.
        long now = Util.getMillis();
        Long missed = MISSES.get(fullPath);
        if (missed != null && now - missed < 1000) return false;
        boolean found = ClientPackTextures.has(fullPath)
            || Minecraft.getInstance().getResourceManager().getResource(fullPath).isPresent();
        if (found) {
            EXISTS.put(fullPath, true);
            MISSES.remove(fullPath);
        } else {
            MISSES.put(fullPath, now);
        }
        return found;
    }

    static void warnMissing(ResourceLocation id) {
        if (WARNED.add(id)) Apoli.LOGGER.warn("[Apoli] apoli:replace_texture: there is no texture {}", id);
    }

    static void warnAtlas(ResourceLocation texture, ResourceLocation atlas) {
        if (WARNED.add(texture)) {
            Apoli.LOGGER.warn("[Apoli] apoli:replace_texture: {} isn't in the atlas {}, so it can't replace a texture drawn from it."
                + " Put it in the same folder as the texture it replaces.", texture, atlas);
        }
    }

    static void warnCondition(RuntimeException e) {
        if (!warnedCondition) {
            warnedCondition = true;
            Apoli.LOGGER.warn("[Apoli] apoli:replace_texture: a condition failed while drawing", e);
        }
    }
}
