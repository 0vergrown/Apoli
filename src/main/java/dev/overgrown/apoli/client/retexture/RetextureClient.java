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
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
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
import net.minecraft.world.level.block.Blocks;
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

public final class RetextureClient {
    private RetextureClient() {}

    private static final PowerTypeGate IN_USE = new PowerTypeGate(ReplaceTexturePower.CANONICAL);
    private static volatile Retexture local = Retexture.EMPTY;
    private static final Map<Entity, Others> OTHERS = new WeakHashMap<>();
    private static final Map<ResourceLocation, Boolean> EXISTS = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Long> MISSES = new ConcurrentHashMap<>();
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
        List<ReplaceTexturePower.Config> configs = player == null || !IN_USE.inUse()
            || !PowerLookup.holdsType(player, ReplaceTexturePower.CANONICAL) ? List.of()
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

    private static void pruneOthers(@Nullable ClientLevel level) {
        if (OTHERS.isEmpty()) return;
        if (level != othersLevel.get()) {
            OTHERS.clear();
        } else if (level != null && level.getGameTime() % 100 == 0) {
            OTHERS.values().removeIf(o -> o.retexture.holder == null || o.retexture.holder.isRemoved());
        }
    }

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

    @Nullable
    private static Retexture others(@Nullable Entity entity) {
        if (entity == null || !IN_USE.inUse() || !PowerLookup.holdsType(entity, ReplaceTexturePower.CANONICAL)) return null;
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

    public static ResourceLocation bound(ResourceLocation texture) {
        Retexture r = local;
        return r.plainSwaps == 0 ? texture : r.plain(texture);
    }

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

    private static long maskFor(Retexture r) {
        if (r.maskGeneration == DrawContext.generation) return r.lastMask;
        long mask = r.contextMask(DrawContext.entity, DrawContext.stack, DrawContext.state, DrawContext.pos);
        r.lastMask = mask;
        r.maskGeneration = DrawContext.generation;
        return mask;
    }

    private static final Map<ResourceLocation, String> ATLAS_FOLDERS = Map.of(
        TextureAtlas.LOCATION_PARTICLES, "particle/",
        new ResourceLocation("textures/atlas/paintings.png"), "painting/",
        new ResourceLocation("textures/atlas/mob_effects.png"), "mob_effect/");

    public static TextureAtlasSprite atlasSprite(TextureAtlasSprite sprite) {
        if (!RenderSystem.isOnRenderThread()) return sprite;
        Retexture r = local;
        boolean context = DrawContext.any();
        Retexture theirs = context ? others(DrawContext.entity) : null;
        boolean localPlain = !context || r.contextSwaps == 0;
        if (r.plainSwaps == 0 && localPlain && theirs == null) return sprite;
        if (reloading()) return sprite;
        TextureAtlasSprite out = null;
        if (localPlain) {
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
        ResourceLocation texture = folder.isEmpty() ? name : new ResourceLocation(name.getNamespace(), folder + name.getPath());
        ResourceLocation to = r.inAtlas(texture, mask);
        if (to == null) return null;
        r.pendingAtlas = true;
        if (!to.getPath().startsWith(folder)) {
            warnAtlas(to, atlas);
            return null;
        }
        ResourceLocation spriteName = folder.isEmpty() ? to : new ResourceLocation(to.getNamespace(), to.getPath().substring(folder.length()));
        if (!(Minecraft.getInstance().getTextureManager().getTexture(atlas, null) instanceof TextureAtlas textureAtlas)) return null;
        TextureAtlasSprite out = textureAtlas.getSprite(spriteName);
        if (out.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
            warnAtlas(to, atlas);
            return null;
        }
        return out;
    }

    public static BakedModel blockModel(BlockState state, BakedModel model) {
        Retexture r = local;
        return r.blockSwaps == 0 || reloading() ? model : r.block(state, model);
    }

    private static boolean reloading() {
        return Minecraft.getInstance().getOverlay() != null;
    }

    public static RenderType chunkLayer(BlockState state, RenderType layer) {
        Retexture r = local;
        if (r.blockSwaps == 0 || layer != RenderType.solid()) return layer;
        return r.seeThroughOf(state).any() ? RenderType.cutout() : layer;
    }

    public static BlockState chunkLayerState(BlockState state) {
        Retexture r = local;
        if (r.blockSwaps == 0 || !r.seeThroughOf(state).any()) return state;
        return ItemBlockRenderTypes.getChunkRenderType(state) == RenderType.cutout() ? Blocks.GLASS.defaultBlockState() : state;
    }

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

    public static boolean seeThroughAt(BlockGetter level, BlockPos pos) {
        Retexture r = local;
        return r.blockSwaps != 0 && r.seeThrough(level.getBlockState(pos));
    }

    public static boolean seeThroughIn(BlockGetter view, BlockState state) {
        Retexture r = local;
        if (r.blockSwaps == 0 || !clientView(view)) return false;
        return r.seeThrough(state);
    }

    private static boolean clientView(BlockGetter view) {
        return !(view instanceof CollisionGetter || view instanceof ChunkAccess || view == EmptyBlockGetter.INSTANCE);
    }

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

    static boolean exists(ResourceLocation fullPath) {
        Boolean known = EXISTS.get(fullPath);
        if (known != null) return known;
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
