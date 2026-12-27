package dev.overgrown.apoli.client.light;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public final class EntityLightLayer implements LightChunkGetter {
    private final ClientLevel level;
    private final LevelLightEngine covered;
    private final BlockLightEngine engine;
    private final Long2IntOpenHashMap emissions = new Long2IntOpenHashMap();
    private final Long2IntOpenHashMap held = new Long2IntOpenHashMap();
    private final LongArrayList released = new LongArrayList();
    private final LongOpenHashSet touched = new LongOpenHashSet();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private boolean disturbed;
    private volatile @Nullable Combined combined;

    EntityLightLayer(ClientLevel level) {
        this.level = level;
        this.covered = level.getLightEngine();
        this.engine = new BlockLightEngine(this);
    }

    ClientLevel level() {
        return this.level;
    }

    boolean covers(LevelLightEngine engine) {
        return this.covered == engine;
    }

    LayerLightEventListener over(LayerLightEventListener natural) {
        Combined current = this.combined;
        if (current == null || current.natural != natural) this.combined = current = new Combined(natural, this.engine);
        return current;
    }

    public int emissionAt(long pos) {
        return this.emissions.get(pos);
    }

    void set(long pos, int emission) {
        if (emission > 0) this.emissions.put(pos, emission);
        else this.emissions.remove(pos);
        this.engine.checkBlock(this.cursor.set(pos));
    }

    void hold(long pos) {
        long section = SectionPos.blockToSection(pos);
        if (this.held.addTo(section, 1) == 0) this.engine.updateSectionStatus(SectionPos.of(section), false);
    }

    void release(long pos) {
        this.released.add(SectionPos.blockToSection(pos));
    }

    void blockChanged(BlockPos pos) {
        this.engine.checkBlock(pos);
        this.disturbed = true;
    }

    boolean disturbed() {
        return this.disturbed;
    }

    boolean hasWork() {
        return this.engine.hasLightWork();
    }

    void run() {
        this.engine.runLightUpdates();
        for (int i = 0; i < this.released.size(); i++) {
            long section = this.released.getLong(i);
            if (this.held.addTo(section, -1) > 1) continue;
            this.held.remove(section);
            this.engine.updateSectionStatus(SectionPos.of(section), true);
        }
        this.released.clear();
        this.touched.clear();
        this.disturbed = false;
    }

    void touch(long pos, int reach) {
        int x = BlockPos.getX(pos);
        int y = BlockPos.getY(pos);
        int z = BlockPos.getZ(pos);
        for (int dx = -1; dx <= 1; dx++) {
            int alongX = steps(x, dx);
            if (alongX > reach) continue;
            for (int dy = -1; dy <= 1; dy++) {
                int alongY = alongX + steps(y, dy);
                if (alongY > reach) continue;
                for (int dz = -1; dz <= 1; dz++) {
                    if (alongY + steps(z, dz) > reach) continue;
                    this.touched.add(SectionPos.asLong(SectionPos.blockToSectionCoord(x) + dx,
                        SectionPos.blockToSectionCoord(y) + dy, SectionPos.blockToSectionCoord(z) + dz));
                }
            }
        }
    }

    private static int steps(int coordinate, int direction) {
        int inside = SectionPos.sectionRelative(coordinate);
        return direction == 0 ? 0 : direction < 0 ? inside + 1 : 16 - inside;
    }

    int chunksAround(long pos) {
        int x = SectionPos.blockToSectionCoord(BlockPos.getX(pos));
        int z = SectionPos.blockToSectionCoord(BlockPos.getZ(pos));
        int chunks = 0;
        for (int i = 0; i < 9; i++) {
            if (this.getChunkForLighting(x + i % 3 - 1, z + i / 3 - 1) != null) chunks |= 1 << i;
        }
        return chunks;
    }

    @Override
    public @Nullable LightChunk getChunkForLighting(int x, int z) {
        return this.level.getChunkSource().getChunkForLighting(x, z);
    }

    @Override
    public void onLightUpdate(LightLayer light, SectionPos section) {
        if (this.touched.contains(section.asLong())) this.level.getChunkSource().onLightUpdate(light, section);
    }

    @Override
    public BlockGetter getLevel() {
        return this.level;
    }

    private record Combined(LayerLightEventListener natural, BlockLightEngine entities) implements LayerLightEventListener {
        @Override
        public int getLightValue(BlockPos pos) {
            int light = this.natural.getLightValue(pos);
            return light >= 15 ? light : Math.max(light, this.entities.getLightValue(pos));
        }

        @Override
        public @Nullable DataLayer getDataLayerData(SectionPos section) {
            DataLayer world = this.natural.getDataLayerData(section);
            DataLayer glow = this.entities.getDataLayerData(section);
            if (glow == null || glow.isEmpty()) return world;
            if (world == null || world.isEmpty()) return glow;
            DataLayer both = world.copy();
            byte[] into = both.getData();
            byte[] from = glow.getData();
            for (int i = 0; i < into.length; i++) {
                into[i] = (byte) (Math.max(into[i] & 0xF0, from[i] & 0xF0) | Math.max(into[i] & 0x0F, from[i] & 0x0F));
            }
            return both;
        }

        @Override
        public void checkBlock(BlockPos pos) {
            this.natural.checkBlock(pos);
        }

        @Override
        public boolean hasLightWork() {
            return this.natural.hasLightWork();
        }

        @Override
        public int runLightUpdates() {
            return this.natural.runLightUpdates();
        }

        @Override
        public void updateSectionStatus(SectionPos section, boolean empty) {
            this.natural.updateSectionStatus(section, empty);
        }

        @Override
        public void setLightEnabled(ChunkPos chunk, boolean enabled) {
            this.natural.setLightEnabled(chunk, enabled);
        }

        @Override
        public void propagateLightSources(ChunkPos chunk) {
            this.natural.propagateLightSources(chunk);
        }
    }
}
