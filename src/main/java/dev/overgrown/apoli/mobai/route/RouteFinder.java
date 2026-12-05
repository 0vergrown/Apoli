package dev.overgrown.apoli.mobai.route;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A* over block positions for a player: walking, sprinting, diagonals, steps up and down, drops, gap jumps, ladders,
 * swimming, and (when allowed) breaking blocks in the way, bridging gaps and pillaring up. Costs are in ticks. When the
 * search runs out of nodes it returns the route to the closest point it found, so the player keeps going and searches
 * again from there.
 */
public final class RouteFinder {
    private static final double INF = 1.0E9D;
    private static final double WEIGHT = 1.2D;
    private static final int[][] CARDINAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONALS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private final RouteWorld world;
    private final RouteRules rules;
    private final RouteGoal goal;
    private final Map<Long, Node> nodes = new HashMap<>();
    private final FlagCache cache = new FlagCache();
    private Node[] heap = new Node[1024];
    private int size;

    private static final class Node {
        final int x, y, z;
        double g, h;
        Node parent;
        Step step;
        int heapIndex = -1;

        Node(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        double f() {
            return g + h * WEIGHT;
        }
    }

    private RouteFinder(RouteWorld world, RouteRules rules, RouteGoal goal) {
        this.world = world;
        this.rules = rules;
        this.goal = goal;
    }

    /** The route from these feet to the goal, the route to the closest point found, or null when there is none. */
    public static Route find(RouteWorld world, RouteRules rules, RouteGoal goal, int sx, int sy, int sz) {
        return new RouteFinder(world, rules, goal).run(sx, sy, sz);
    }

    private Route run(int sx, int sy, int sz) {
        Node start = new Node(sx, sy, sz);
        start.h = goal.heuristic(sx, sy, sz);
        nodes.put(Step.pack(sx, sy, sz), start);
        push(start);
        Node best = start;
        int expanded = 0;
        while (size > 0 && expanded < rules.maxNodes) {
            Node n = poll();
            if (goal.isEnd(n.x, n.y, n.z)) return build(sx, sy, sz, n, true);
            expanded++;
            if (n.h < best.h || (n.h == best.h && n.g < best.g)) best = n;
            expand(n);
        }
        // Out of nodes or nowhere left to go: head for the closest point if it is a real step closer.
        if (best != start && start.h - best.h > Costs.SPRINT * 3) return build(sx, sy, sz, best, false);
        return null;
    }

    private Route build(int sx, int sy, int sz, Node end, boolean reached) {
        List<Step> steps = new ArrayList<>();
        for (Node n = end; n.parent != null; n = n.parent) steps.add(n.step);
        Collections.reverse(steps);
        return new Route(sx, sy, sz, steps, reached);
    }

    // ---- world queries ----

    private int f(int x, int y, int z) {
        long key = Step.pack(x, y, z);
        int v = cache.get(key);
        if (v == FlagCache.MISSING) {
            v = world.flags(x, y, z);
            cache.put(key, v);
        }
        return v;
    }

    private boolean has(int x, int y, int z, int flag) {
        return (f(x, y, z) & flag) != 0;
    }

    private boolean pass(int x, int y, int z) {
        int v = f(x, y, z);
        return (v & (RouteWorld.PASS | RouteWorld.OPENABLE)) != 0 && (v & (RouteWorld.DANGER | RouteWorld.LAVA | RouteWorld.UNKNOWN)) == 0;
    }

    private boolean floor(int x, int y, int z) {
        int v = f(x, y, z);
        return (v & RouteWorld.FLOOR) != 0 && (v & (RouteWorld.DANGER | RouteWorld.UNKNOWN | RouteWorld.TALL)) == 0;
    }

    private boolean water(int x, int y, int z) {
        return (f(x, y, z) & (RouteWorld.WATER | RouteWorld.UNKNOWN)) == RouteWorld.WATER;
    }

    private boolean replaceable(int x, int y, int z) {
        int v = f(x, y, z);
        return (v & RouteWorld.REPLACEABLE) != 0 && (v & (RouteWorld.UNKNOWN | RouteWorld.LAVA)) == 0;
    }

    /** Cost to make this cell walkable (0 when it already is), adding it to {@code breaks}; INF when it can't be. */
    private double clear(int x, int y, int z, List<Long> breaks) {
        if (pass(x, y, z)) return 0.0D;
        int v = f(x, y, z);
        if (!rules.breakBlocks || (v & (RouteWorld.UNKNOWN | RouteWorld.LAVA | RouteWorld.WATER | RouteWorld.DANGER)) != 0) return INF;
        // Never let liquid in, and never bring sand or gravel down on the player.
        if (has(x, y + 1, z, RouteWorld.WATER | RouteWorld.LAVA | RouteWorld.FALLS)) return INF;
        if (has(x + 1, y, z, RouteWorld.WATER | RouteWorld.LAVA) || has(x - 1, y, z, RouteWorld.WATER | RouteWorld.LAVA)
            || has(x, y, z + 1, RouteWorld.WATER | RouteWorld.LAVA) || has(x, y, z - 1, RouteWorld.WATER | RouteWorld.LAVA)) return INF;
        float t = world.breakTicks(x, y, z);
        if (t < 0.0F || t > rules.maxBreakTicks) return INF;
        breaks.add(Step.pack(x, y, z));
        return t + Costs.BREAK_EXTRA;
    }

    private double penalty(int x, int y, int z) {
        float p = world.penalty(x, y, z);
        return p < 0.0F ? INF : p;
    }

    private static long[] arr(List<Long> list) {
        long[] a = new long[list.size()];
        for (int i = 0; i < a.length; i++) a[i] = list.get(i);
        return a;
    }

    // ---- moves ----

    private void expand(Node n) {
        int x = n.x, y = n.y, z = n.z;
        boolean inWater = water(x, y, z);
        boolean onClimb = has(x, y, z, RouteWorld.CLIMB);
        for (int[] d : CARDINAL) {
            traverse(n, d[0], d[1], inWater);
            ascend(n, d[0], d[1]);
            if (!inWater) {
                dropInto(n, d[0], d[1]);
                if (rules.parkour && !onClimb) parkour(n, d[0], d[1]);
            }
        }
        if (rules.diagonal && !inWater) for (int[] d : DIAGONALS) diagonal(n, d[0], d[1]);
        vertical(n, inWater, onClimb);
    }

    private void traverse(Node n, int dx, int dz, boolean inWater) {
        int x = n.x + dx, y = n.y, z = n.z + dz;
        List<Long> breaks = new ArrayList<>(2);
        double c = clear(x, y + 1, z, breaks);
        if (c >= INF) return;
        c += clear(x, y, z, breaks);
        if (c >= INF) return;
        boolean destWater = water(x, y, z);
        if (inWater || destWater) {
            if (!rules.swim && destWater) return;
            if (!destWater && !floor(x, y - 1, z)) return;
            offer(n, x, y, z, Costs.SWIM + c, new Step(destWater ? Step.SWIM : Step.WALK, x, y, z, arr(breaks), Step.NONE, Step.NONE, false));
            return;
        }
        if (floor(x, y - 1, z) || has(x, y, z, RouteWorld.CLIMB)) {
            boolean sprint = rules.sprint && breaks.isEmpty();
            offer(n, x, y, z, (sprint ? Costs.SPRINT : Costs.WALK) + c,
                new Step(Step.WALK, x, y, z, arr(breaks), Step.NONE, Step.NONE, sprint));
        } else if (rules.canPlace() && replaceable(x, y - 1, z) && !has(x, y - 1, z, RouteWorld.WATER)
            && (floor(n.x, y - 1, n.z) || placedUnder(n))) {
            offer(n, x, y, z, Costs.WALK + Costs.PLACE + c,
                new Step(Step.BRIDGE, x, y, z, arr(breaks), Step.pack(x, y - 1, z), Step.pack(n.x, y - 1, n.z), false));
        }
    }

    /** Whether the block under this node is one the route itself placed. */
    private static boolean placedUnder(Node n) {
        return n.step != null && n.step.place == Step.pack(n.x, n.y - 1, n.z);
    }

    private void ascend(Node n, int dx, int dz) {
        int x = n.x + dx, y = n.y + 1, z = n.z + dz;
        List<Long> breaks = new ArrayList<>(3);
        double c = clear(n.x, n.y + 2, n.z, breaks);
        if (c >= INF) return;
        c += clear(x, y + 1, z, breaks);
        if (c >= INF) return;
        c += clear(x, y, z, breaks);
        if (c >= INF) return;
        long place = Step.NONE, against = Step.NONE;
        if (!floor(x, y - 1, z)) {
            if (!rules.canPlace() || !replaceable(x, y - 1, z) || !floor(x, y - 2, z)) return;
            place = Step.pack(x, y - 1, z);
            against = Step.pack(x, y - 2, z);
            c += Costs.PLACE;
        }
        offer(n, x, y, z, Costs.WALK + Costs.JUMP + c, new Step(Step.ASCEND, x, y, z, arr(breaks), place, against, false));
    }

    private void dropInto(Node n, int dx, int dz) {
        int x = n.x + dx, z = n.z + dz, y = n.y;
        List<Long> breaks = new ArrayList<>(2);
        double c = clear(x, y + 1, z, breaks);
        if (c >= INF) return;
        c += clear(x, y, z, breaks);
        if (c >= INF) return;
        int limit = Math.max(rules.maxFall, rules.swim ? rules.maxFallWater : 0);
        for (int k = 1; k <= limit + 1; k++) {
            int cy = y - k;
            if (water(x, cy, z)) {
                if (!rules.swim || k - 1 > rules.maxFallWater) return;
                offer(n, x, cy, z, Costs.WALK * 0.8D + Costs.fall(k) + c,
                    new Step(k == 1 ? Step.DESCEND : Step.FALL, x, cy, z, arr(breaks), Step.NONE, Step.NONE, false));
                return;
            }
            if (!pass(x, cy, z)) return;
            if (floor(x, cy - 1, z)) {
                if (k > rules.maxFall) return;
                offer(n, x, cy, z, Costs.WALK * 0.8D + Costs.fall(k) + c,
                    new Step(k == 1 ? Step.DESCEND : Step.FALL, x, cy, z, arr(breaks), Step.NONE, Step.NONE, false));
                return;
            }
            if (has(x, cy - 1, z, RouteWorld.LAVA | RouteWorld.DANGER | RouteWorld.UNKNOWN)) return;
        }
    }

    private void parkour(Node n, int dx, int dz) {
        int y = n.y;
        if (!pass(n.x, y + 2, n.z)) return;
        int gx = n.x + dx, gz = n.z + dz;
        if (floor(gx, y - 1, gz) || has(gx, y - 1, gz, RouteWorld.CLIMB)) return;
        for (int i = 1; i <= 4; i++) {
            int x = n.x + dx * i, z = n.z + dz * i;
            boolean open = pass(x, y, z) && pass(x, y + 1, z) && pass(x, y + 2, z);
            if (!open) {
                // One gap and a step up: a sprint jump lands on the block.
                if (i == 2 && rules.sprint && floor(x, y, z) && pass(x, y + 1, z) && pass(x, y + 2, z) && pass(x, y + 3, z)
                    && pass(gx, y + 3, gz) && pass(n.x, y + 3, n.z)) {
                    offer(n, x, y + 1, z, Costs.WALK * 2 + Costs.JUMP * 2 + penalty(x, y + 1, z),
                        new Step(Step.PARKOUR, x, y + 1, z, new long[0], Step.NONE, Step.NONE, true));
                }
                return;
            }
            if (i == 1) continue;
            if (floor(x, y - 1, z)) {
                if (i == 4 && !rules.sprint) return;
                double cost = i == 4 ? Costs.SPRINT * 4 : Costs.WALK * i;
                offer(n, x, y, z, cost + Costs.JUMP + penalty(x, y, z),
                    new Step(Step.PARKOUR, x, y, z, new long[0], Step.NONE, Step.NONE, i >= 3 && rules.sprint));
                return;
            }
            if (has(x, y - 1, z, RouteWorld.CLIMB | RouteWorld.UNKNOWN)) return;
        }
    }

    private void diagonal(Node n, int dx, int dz) {
        int x = n.x + dx, y = n.y, z = n.z + dz;
        if (!pass(x, y, z) || !pass(x, y + 1, z) || !floor(x, y - 1, z)) return;
        if (has(n.x + dx, y, n.z, RouteWorld.DANGER) || has(n.x + dx, y + 1, n.z, RouteWorld.DANGER)
            || has(n.x, y, n.z + dz, RouteWorld.DANGER) || has(n.x, y + 1, n.z + dz, RouteWorld.DANGER)) return;
        boolean a = pass(n.x + dx, y, n.z) && pass(n.x + dx, y + 1, n.z);
        boolean b = pass(n.x, y, n.z + dz) && pass(n.x, y + 1, n.z + dz);
        if (!a && !b) return;
        boolean sprint = rules.sprint && a && b;
        offer(n, x, y, z, (sprint ? Costs.SPRINT : Costs.WALK) * Math.sqrt(2.0D) + (a && b ? 0.0D : 1.0D),
            new Step(Step.DIAGONAL, x, y, z, new long[0], Step.NONE, Step.NONE, sprint));
    }

    private void vertical(Node n, boolean inWater, boolean onClimb) {
        int x = n.x, y = n.y, z = n.z;
        // Up.
        if (onClimb && pass(x, y + 1, z) && pass(x, y + 2, z)) {
            offer(n, x, y + 1, z, Costs.LADDER_UP, new Step(Step.CLIMB_UP, x, y + 1, z, new long[0], Step.NONE, Step.NONE, false));
        } else if (inWater && rules.swim && water(x, y + 1, z)) {
            offer(n, x, y + 1, z, Costs.SWIM, new Step(Step.SWIM, x, y + 1, z, new long[0], Step.NONE, Step.NONE, false));
        } else if (!inWater && !onClimb && rules.canPlace() && replaceable(x, y, z) && !has(x, y, z, RouteWorld.WATER)) {
            List<Long> breaks = new ArrayList<>(1);
            double c = clear(x, y + 2, z, breaks);
            if (c < INF) {
                offer(n, x, y + 1, z, Costs.PLACE + Costs.JUMP * 2 + c,
                    new Step(Step.PILLAR, x, y + 1, z, arr(breaks), Step.pack(x, y, z), Step.pack(x, y - 1, z), false));
            }
        }
        // Down.
        if (has(x, y - 1, z, RouteWorld.CLIMB) && pass(x, y - 1, z)) {
            offer(n, x, y - 1, z, Costs.LADDER_DOWN, new Step(Step.CLIMB_DOWN, x, y - 1, z, new long[0], Step.NONE, Step.NONE, false));
        } else if (inWater && rules.swim && water(x, y - 1, z)) {
            offer(n, x, y - 1, z, Costs.SWIM, new Step(Step.SWIM, x, y - 1, z, new long[0], Step.NONE, Step.NONE, false));
        } else if (!inWater && rules.breakBlocks && !pass(x, y - 1, z) && floor(x, y - 2, z)) {
            List<Long> breaks = new ArrayList<>(1);
            double c = clear(x, y - 1, z, breaks);
            if (c < INF) {
                offer(n, x, y - 1, z, c + Costs.fall(1),
                    new Step(Step.DIG_DOWN, x, y - 1, z, arr(breaks), Step.NONE, Step.NONE, false));
            }
        }
    }

    private void offer(Node from, int x, int y, int z, double cost, Step step) {
        if (cost >= INF) return;
        double p = penalty(x, y, z);
        if (p >= INF) return;
        double g = from.g + cost + p;
        long key = Step.pack(x, y, z);
        Node n = nodes.get(key);
        if (n == null) {
            n = new Node(x, y, z);
            n.h = goal.heuristic(x, y, z);
            nodes.put(key, n);
        } else if (g >= n.g - 0.01D) {
            return;
        }
        n.g = g;
        n.parent = from;
        n.step = step;
        if (n.heapIndex >= 0) up(n.heapIndex);
        else push(n);
    }

    // ---- binary heap on f ----

    private void push(Node n) {
        if (size == heap.length) heap = Arrays.copyOf(heap, size * 2);
        heap[size] = n;
        n.heapIndex = size;
        up(size++);
    }

    private Node poll() {
        Node top = heap[0];
        top.heapIndex = -1;
        Node last = heap[--size];
        heap[size] = null;
        if (size > 0) {
            heap[0] = last;
            last.heapIndex = 0;
            down(0);
        }
        return top;
    }

    private void up(int i) {
        Node n = heap[i];
        double f = n.f();
        while (i > 0) {
            int p = (i - 1) >>> 1;
            Node parent = heap[p];
            if (parent.f() <= f) break;
            heap[i] = parent;
            parent.heapIndex = i;
            i = p;
        }
        heap[i] = n;
        n.heapIndex = i;
    }

    private void down(int i) {
        Node n = heap[i];
        double f = n.f();
        while (true) {
            int l = i * 2 + 1;
            if (l >= size) break;
            int r = l + 1;
            int c = r < size && heap[r].f() < heap[l].f() ? r : l;
            if (heap[c].f() >= f) break;
            heap[i] = heap[c];
            heap[i].heapIndex = i;
            i = c;
        }
        heap[i] = n;
        n.heapIndex = i;
    }

    /** Open-addressed long → int map for block flags. */
    private static final class FlagCache {
        static final int MISSING = Integer.MIN_VALUE;
        private long[] keys = new long[1 << 14];
        private int[] values = new int[1 << 14];
        private boolean[] used = new boolean[1 << 14];
        private int count;

        int get(long key) {
            int mask = keys.length - 1;
            int i = mix(key) & mask;
            while (used[i]) {
                if (keys[i] == key) return values[i];
                i = (i + 1) & mask;
            }
            return MISSING;
        }

        void put(long key, int value) {
            if (count * 2 >= keys.length) grow();
            int mask = keys.length - 1;
            int i = mix(key) & mask;
            while (used[i]) {
                if (keys[i] == key) {
                    values[i] = value;
                    return;
                }
                i = (i + 1) & mask;
            }
            used[i] = true;
            keys[i] = key;
            values[i] = value;
            count++;
        }

        private void grow() {
            long[] k = keys;
            int[] v = values;
            boolean[] u = used;
            keys = new long[k.length * 2];
            values = new int[k.length * 2];
            used = new boolean[k.length * 2];
            count = 0;
            for (int i = 0; i < k.length; i++) if (u[i]) put(k[i], v[i]);
        }

        private static int mix(long key) {
            long h = key * 0x9E3779B97F4A7C15L;
            return (int) (h ^ (h >>> 32));
        }
    }
}
