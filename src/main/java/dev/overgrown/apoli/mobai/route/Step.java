package dev.overgrown.apoli.mobai.route;

/**
 * One move of a route: where the feet end up, which blocks have to be broken first (top first), and which block has
 * to be placed (and against which neighbour) before the move can be made.
 */
public final class Step {
    public static final int WALK = 0, DIAGONAL = 1, ASCEND = 2, DESCEND = 3, FALL = 4, PARKOUR = 5, PILLAR = 6,
        DIG_DOWN = 7, CLIMB_UP = 8, CLIMB_DOWN = 9, SWIM = 10, BRIDGE = 11;
    public static final long NONE = Long.MIN_VALUE;

    public final int kind;
    public final int x, y, z;
    public final long[] breaks;
    /** Where a block goes, or {@link #NONE}. */
    public final long place;
    /** The block it is placed against. */
    public final long against;
    public final boolean sprint;

    public Step(int kind, int x, int y, int z, long[] breaks, long place, long against, boolean sprint) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.z = z;
        this.breaks = breaks;
        this.place = place;
        this.against = against;
        this.sprint = sprint;
    }

    public boolean at(int fx, int fy, int fz) {
        return fx == x && fy == y && fz == z;
    }

    /** Moves that end standing (or floating) still before the next can start. */
    public boolean needsFooting() {
        return kind == ASCEND || kind == PARKOUR || kind == PILLAR || kind == FALL || kind == DESCEND || kind == DIG_DOWN;
    }

    // Packed block positions: 26 bits x, 26 bits z, 12 bits y, as vanilla's BlockPos.asLong.
    public static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (long) (y & 0xFFF);
    }

    public static int px(long p) {
        return (int) (p >> 38);
    }

    public static int py(long p) {
        return (int) (p << 52 >> 52);
    }

    public static int pz(long p) {
        return (int) (p << 26 >> 38);
    }
}
