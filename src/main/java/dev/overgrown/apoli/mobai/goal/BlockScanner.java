package dev.overgrown.apoli.mobai.goal;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Finds blocks around a point a few chunk sections per tick, nearest sections first. Sections that can't hold a
 * matching block (by their palette) are skipped without looking inside.
 */
final class BlockScanner {
    private static final int MAX_RESULTS = 256;

    private final Predicate<BlockState> states;
    private final BiPredicate<BlockPos, BlockState> extra;
    private final int range;
    private ServerLevel level;
    private BlockPos center;
    private List<long[]> queue;
    private int next;
    private final LongArrayList found = new LongArrayList();
    private List<BlockPos> results = List.of();
    private boolean running;

    BlockScanner(Predicate<BlockState> states, BiPredicate<BlockPos, BlockState> extra, int range) {
        this.states = states;
        this.extra = extra;
        this.range = Math.max(1, Math.min(range, 128));
    }

    boolean running() {
        return running;
    }

    void start(ServerLevel level, BlockPos center) {
        this.level = level;
        this.center = center.immutable();
        queue = new ArrayList<>();
        int cr = (range >> 4) + 1;
        int minSy = Math.max(level.getMinSection(), SectionPos.blockToSectionCoord(center.getY() - range));
        int maxSy = Math.min(level.getMaxSection() - 1, SectionPos.blockToSectionCoord(center.getY() + range));
        int ccx = center.getX() >> 4, ccz = center.getZ() >> 4;
        for (int cx = ccx - cr; cx <= ccx + cr; cx++) {
            for (int cz = ccz - cr; cz <= ccz + cr; cz++) {
                for (int sy = minSy; sy <= maxSy; sy++) queue.add(new long[] {cx, sy, cz});
            }
        }
        double mx = center.getX() - 8, my = center.getY() - 8, mz = center.getZ() - 8;
        queue.sort(Comparator.comparingDouble(s -> sq(s[0] * 16 - mx, s[1] * 16 - my, s[2] * 16 - mz)));
        next = 0;
        found.clear();
        running = true;
    }

    /** Scans up to {@code budget} sections; true once the scan is done and {@link #results()} is fresh. */
    boolean tick(int budget) {
        if (!running) return false;
        for (int n = 0; n < budget && next < queue.size() && found.size() < MAX_RESULTS; n++) scan(queue.get(next++));
        if (next < queue.size() && found.size() < MAX_RESULTS) return false;
        running = false;
        List<BlockPos> list = new ArrayList<>(found.size());
        for (int i = 0; i < found.size(); i++) list.add(BlockPos.of(found.getLong(i)));
        list.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
        results = list;
        return true;
    }

    List<BlockPos> results() {
        return results;
    }

    private void scan(long[] s) {
        int cx = (int) s[0], sy = (int) s[1], cz = (int) s[2];
        LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
        if (chunk == null) return;
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
        if (section.hasOnlyAir() || !section.maybeHas(states)) return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = cx << 4, by = sy << 4, bz = cz << 4;
        for (int y = 0; y < 16; y++) {
            int wy = by + y;
            if (Math.abs(wy - center.getY()) > range) continue;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = section.getBlockState(x, y, z);
                    if (!states.test(state)) continue;
                    pos.set(bx + x, wy, bz + z);
                    if (Math.abs(pos.getX() - center.getX()) > range || Math.abs(pos.getZ() - center.getZ()) > range) continue;
                    if (extra != null && !extra.test(pos, state)) continue;
                    found.add(pos.asLong());
                    if (found.size() >= MAX_RESULTS) return;
                }
            }
        }
    }

    private static double sq(double a, double b, double c) {
        return a * a + b * b + c * c;
    }
}
