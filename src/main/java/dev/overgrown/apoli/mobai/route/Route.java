package dev.overgrown.apoli.mobai.route;

import java.util.List;

/** A found route: the feet it starts from, its steps, and whether it reaches the goal or only gets closer. */
public final class Route {
    public final int sx, sy, sz;
    public final List<Step> steps;
    public final boolean reached;

    public Route(int sx, int sy, int sz, List<Step> steps, boolean reached) {
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.steps = steps;
        this.reached = reached;
    }

    public int size() {
        return steps.size();
    }

    /** Where the feet are before step {@code i}. */
    public int fromX(int i) {
        return i == 0 ? sx : steps.get(i - 1).x;
    }

    public int fromY(int i) {
        return i == 0 ? sy : steps.get(i - 1).y;
    }

    public int fromZ(int i) {
        return i == 0 ? sz : steps.get(i - 1).z;
    }

    /**
     * Which step the player is on, given where their feet are: the next one after any step whose end they stand on
     * (looking a few ahead, for skipped corners, and back, for knock-backs), or {@code current} when none matches.
     */
    public int locate(int current, int fx, int fy, int fz, boolean footing) {
        int n = steps.size();
        for (int i = Math.max(0, current - 4); i < Math.min(n, current + 5); i++) {
            Step s = steps.get(i);
            if (s.at(fx, fy, fz) && (footing || !s.needsFooting())) {
                if (i + 1 > current || i + 1 < current - 1) return i + 1;
            }
        }
        if (current > 0 && current < n && fx == fromX(current) && fy == fromY(current) && fz == fromZ(current)) return current;
        return current;
    }

    /** Squared distance from the feet to the nearest point on the route (start and step ends), in blocks. */
    public double distanceSq(double x, double y, double z) {
        double best = sq(x - sx - 0.5D, y - sy, z - sz - 0.5D);
        for (Step s : steps) best = Math.min(best, sq(x - s.x - 0.5D, y - s.y, z - s.z - 0.5D));
        return best;
    }

    private static double sq(double a, double b, double c) {
        return a * a + b * b + c * c;
    }
}
