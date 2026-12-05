package dev.overgrown.apoli.mobai.route;

/** Where a route ends (feet positions), and a guess at the cost of getting there. */
public interface RouteGoal {
    boolean isEnd(int x, int y, int z);

    double heuristic(int x, int y, int z);

    static double estimate(double dx, double dy, double dz) {
        double flat = Math.sqrt(dx * dx + dz * dz) * Costs.SPRINT;
        double vertical = dy > 0 ? dy * (Costs.WALK + Costs.JUMP) : -dy * Costs.FALL_PER_BLOCK;
        return flat + vertical;
    }

    /** Feet within {@code range} blocks of a point. */
    static RouteGoal near(double x, double y, double z, double range) {
        double r2 = range * range;
        return new RouteGoal() {
            @Override
            public boolean isEnd(int fx, int fy, int fz) {
                double dx = fx + 0.5D - x, dy = fy - y, dz = fz + 0.5D - z;
                return dx * dx + dz * dz <= r2 && Math.abs(dy) <= Math.max(1.0D, range);
            }

            @Override
            public double heuristic(int fx, int fy, int fz) {
                return estimate(x - fx - 0.5D, y - fy, z - fz - 0.5D);
            }
        };
    }

    /** Standing where the block can be reached to break or use: beside it at feet or head height, on it, or under it. */
    static RouteGoal reach(int bx, int by, int bz) {
        return new RouteGoal() {
            @Override
            public boolean isEnd(int fx, int fy, int fz) {
                int dx = Math.abs(fx - bx), dz = Math.abs(fz - bz);
                if (dx + dz == 1) return by == fy || by == fy + 1;
                if (dx == 0 && dz == 0) return by == fy - 1 || by == fy + 2;
                return false;
            }

            @Override
            public double heuristic(int fx, int fy, int fz) {
                return estimate(bx - fx, by - fy, bz - fz);
            }
        };
    }

    /** Any height at this column, within {@code range}. */
    static RouteGoal column(int x, int z, double range) {
        double r2 = range * range;
        return new RouteGoal() {
            @Override
            public boolean isEnd(int fx, int fy, int fz) {
                double dx = fx - x, dz = fz - z;
                return dx * dx + dz * dz <= r2;
            }

            @Override
            public double heuristic(int fx, int fy, int fz) {
                return Math.sqrt((double) (fx - x) * (fx - x) + (double) (fz - z) * (fz - z)) * Costs.SPRINT;
            }
        };
    }

    /** Exactly these feet. */
    static RouteGoal exact(int x, int y, int z) {
        return new RouteGoal() {
            @Override
            public boolean isEnd(int fx, int fy, int fz) {
                return fx == x && fy == y && fz == z;
            }

            @Override
            public double heuristic(int fx, int fy, int fz) {
                return estimate(x - fx, y - fy, z - fz);
            }
        };
    }
}
