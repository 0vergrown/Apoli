package dev.overgrown.apoli.client.retexture;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.power.builtin.ReplaceTexturePower;
import dev.overgrown.apoli.packassets.client.ClientPackTextures;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerTypeGate;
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
import net.minecraft.world.level.LevelAccessor;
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
 * Client side of apoli:replace_texture. The local player's powers decide how everything looks to them; other entities'
 * powers with "seen_by": "everyone" decide how their own body and the items they carry look. The render hooks call in
 * here and get the original back whenever nothing applies.
 */
public final class RetextureClient {
    private RetextureClient() {}

    private static final PowerTypeGate IN_USE = new PowerTypeGate(ReplaceTexturePower.CANONICAL);
    private static volatile Retexture local = Retexture.EMPTY;
    private static final Map<Entity, Others> OTHERS = new WeakHashMap<>();
    private static final Map<ResourceLocation, Boolean> EXISTS = new ConcurrentHashMap<>();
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
        EXISTS.clear();
    }

    private static void reloaded() {
        ModelTextures.clear();
        SeeThrough.clear();
        EXISTS.clear();
        OTHERS.clear();
        Retexture old = local;
        if (!old.isEmpty()) local = new Retexture(old.holder, old.configs);
    }

    private static List<ReplaceTexturePower.Config> configs(Entity entity, boolean everyoneOnly) {
        List<ReplaceTexturePower.Config> out = new ArrayList<>(2);
        PowerLookup.forEach(entity, ReplaceTexturePower.CANONICAL, ReplaceTexturePower.Config.class, cfg -> {
            if (!everyoneOnly || cfg.seenBy() == ReplaceTexturePower.SeenBy.EVERYONE) out.add(cfg);
        });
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
        List<ReplaceTexturePower.Config> configs = player == null || !IN_USE.inUse() ? List.of() : configs(player, false);
        if (old.holder == player && same(old.configs, configs)) return;
        Retexture next = configs.isEmpty() ? Retexture.EMPTY : new Retexture(player, configs);
        local = next;
        if (mc.levelRenderer != null && mc.level != null && !old.blockSwapList.equals(next.blockSwapList)) redraw(mc, old, next);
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

    /** The "seen_by": "everyone" swaps of another entity, looked up at most once a tick. */
    @Nullable
    private static Retexture others(@Nullable Entity entity) {
        if (entity == null || entity == Minecraft.getInstance().player || !IN_USE.inUse()) return null;
        long now = entity.level().getGameTime();
        Others cached = OTHERS.get(entity);
        if (cached != null && cached.tick == now) return cached.retexture.isEmpty() ? null : cached.retexture;
        List<ReplaceTexturePower.Config> configs = configs(entity, true);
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
     * chest's model texture). Swaps without a condition are also applied when the texture is bound, so this only has
     * work to do while something is known to check conditions against.
     */
    public static ResourceLocation drawnTexture(ResourceLocation texture) {
        if (!DrawContext.any()) return texture;
        Entity e = DrawContext.entity;
        Retexture r = local;
        if (r.contextSwaps != 0 || r.plainSwaps != 0) {
            ResourceLocation out = r.standalone(texture, r.contextMask(e, DrawContext.stack, DrawContext.state, DrawContext.pos));
            if (out != null) return out;
        }
        Retexture theirs = others(e);
        if (theirs != null) {
            ResourceLocation out = theirs.standalone(texture, theirs.contextMask(e, DrawContext.stack, DrawContext.state, DrawContext.pos));
            if (out != null) return out;
        }
        return texture;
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
        if (r.plainSwaps == 0 && (!context || r.contextSwaps == 0) && theirs == null) return sprite;
        ResourceLocation name = sprite.contents().name();
        if (name.equals(MissingTextureAtlasSprite.getLocation())) return sprite;
        ResourceLocation atlas = sprite.atlasLocation();
        String folder = ATLAS_FOLDERS.getOrDefault(atlas, "");
        ResourceLocation texture = folder.isEmpty() ? name : ResourceLocation.fromNamespaceAndPath(name.getNamespace(), folder + name.getPath());
        TextureAtlasSprite out = swapIn(r, atlas, folder, texture,
            context ? r.contextMask(DrawContext.entity, DrawContext.stack, DrawContext.state, DrawContext.pos) : r.plainSwaps);
        if (out == null && theirs != null) {
            out = swapIn(theirs, atlas, folder, texture, theirs.contextMask(DrawContext.entity, DrawContext.stack, DrawContext.state, DrawContext.pos));
        }
        return out == null ? sprite : out;
    }

    /** A particle's sprite; block particles come from block models, which are swapped there. */
    public static TextureAtlasSprite particleSprite(TextureAtlasSprite sprite) {
        return sprite.atlasLocation().equals(TextureAtlas.LOCATION_PARTICLES) ? atlasSprite(sprite) : sprite;
    }

    @Nullable
    private static TextureAtlasSprite swapIn(Retexture r, ResourceLocation atlas, String folder, ResourceLocation texture, long mask) {
        ResourceLocation to = r.inAtlas(texture, mask);
        if (to == null) return null;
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
        return r.blockSwaps == 0 ? model : r.block(state, model);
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

    private static boolean clientView(BlockGetter view) {
        if (view instanceof LevelAccessor level) return level.isClientSide();
        if (view instanceof LevelChunk chunk) return chunk.getLevel().isClientSide();
        return !(view instanceof ChunkAccess || view instanceof CollisionGetter || view == EmptyBlockGetter.INSTANCE);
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
        boolean found = ClientPackTextures.has(fullPath)
            || Minecraft.getInstance().getResourceManager().getResource(fullPath).isPresent();
        // Data pack textures can arrive after joining, so only a hit is remembered.
        if (found) EXISTS.put(fullPath, true);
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
