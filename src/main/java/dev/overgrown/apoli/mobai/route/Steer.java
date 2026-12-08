package dev.overgrown.apoli.mobai.route;

/**
 * Turns a route into key presses for one tick, from where the player really is: which keys walk toward the next
 * step, when to jump (steps up, gap jumps, ladders, water), when to sprint or sneak, and where to look. Runs in the
 * player's own game, so it reacts to their exact position with no network delay. Blocks the route breaks or places
 * are handled by the server; until they are done, the player waits beside them, looking at them.
 */
public final class Steer {
    /** What the player's game can tell about the player and the blocks around them. */
    public interface View {
        double x();

        double y();

        double z();

        boolean onGround();

        boolean inWater();

        boolean onClimbable();

        /** Where the camera faces now; keys are chosen relative to it. */
        float yaw();

        /** No collision here. */
        boolean open(int x, int y, int z);

        /** Can be stood on. */
        boolean solid(int x, int y, int z);
    }

    /** One tick of input. */
    public static final class Out {
        public int forward, left;
        public boolean jump, sneak, sprint;
        /** Where the route wants the camera, when {@link #look} is set. */
        public boolean look;
        public float yaw, pitch;
        /** The move needs this exact facing (gap jumps, pillaring): turn quickly, and ignore other look targets. */
        public boolean exact;
        /** Waiting on a block to be broken or placed. */
        public boolean waiting;
        /** At the end of the route. */
        public boolean done;
    }

    private Route route;
    private int index;

    public void set(Route route, int index) {
        this.route = route;
        this.index = Math.max(0, index);
    }

    public void clear() {
        route = null;
        index = 0;
    }

    public Route route() {
        return route;
    }

    public int index() {
        return index;
    }

    public Out tick(View v) {
        Out out = new Out();
        if (route == null || index >= route.size()) {
            out.done = true;
            return out;
        }
        double x = v.x(), y = v.y(), z = v.z();
        int fx = floor(x), fy = floor(y + 0.5D), fz = floor(z);
        boolean footing = v.onGround() || v.inWater() || v.onClimbable();
        index = route.locate(index, fx, fy, fz, footing);
        if (index >= route.size()) {
            out.done = true;
            return out;
        }
        Step s = route.steps.get(index);
        int sx = route.fromX(index), sy = route.fromY(index), sz = route.fromZ(index);

        // Blocks the server still has to break.
        for (long b : s.breaks) {
            int bx = Step.px(b), by = Step.py(b), bz = Step.pz(b);
            if (!v.open(bx, by, bz)) {
                holdAt(v, out, sx, sz, false);
                lookAt(out, x, y, z, bx + 0.5D, by + 0.5D, bz + 0.5D);
                out.waiting = true;
                return out;
            }
        }
        // Something else in the way (a door the server is opening, or the world changed): wait for it, or a new route.
        if (blocked(v, s, sx, sy, sz)) {
            holdAt(v, out, sx, sz, false);
            lookAt(out, x, y, z, s.x + 0.5D, s.y + 1.0D, s.z + 0.5D);
            out.waiting = true;
            return out;
        }
        // A block the server still has to place.
        if (s.place != Step.NONE) {
            int px = Step.px(s.place), py = Step.py(s.place), pz = Step.pz(s.place);
            if (!v.solid(px, py, pz)) {
                if (s.kind == Step.PILLAR) {
                    holdAt(v, out, sx, sz, false);
                    out.jump = v.onGround();
                    out.look = true;
                    out.exact = true;
                    out.yaw = v.yaw();
                    out.pitch = 90.0F;
                } else {
                    holdAt(v, out, sx, sz, true);
                    lookAt(out, x, y, z, px + 0.5D, py + 0.5D, pz + 0.5D);
                }
                out.waiting = true;
                return out;
            }
        }

        double tx = s.x + 0.5D, tz = s.z + 0.5D;
        switch (s.kind) {
            case Step.PILLAR -> {
                holdAt(v, out, s.x, s.z, false);
                out.jump = v.onGround() && fy < s.y;
                out.look = true;
                out.exact = true;
                out.yaw = v.yaw();
                out.pitch = 90.0F;
                return out;
            }
            case Step.CLIMB_UP -> {
                walk(v, out, tx, tz, 0.1D);
                out.jump = true;
            }
            case Step.CLIMB_DOWN, Step.DIG_DOWN -> holdAt(v, out, s.x, s.z, false);
            case Step.SWIM -> {
                walk(v, out, tx, tz, 0.15D);
                if (s.y >= fy) out.jump = true;
                else out.sneak = true;
            }
            case Step.PARKOUR -> parkour(v, out, s, sx, sy, sz);
            default -> {
                walk(v, out, tx, tz, 0.0D);
                if (s.kind == Step.ASCEND) {
                    double d = flat(x, z, tx, tz);
                    if ((v.onGround() && d <= 1.3D) || v.inWater() || v.onClimbable()) out.jump = true;
                } else if (v.inWater()) {
                    out.jump = true;
                }
                out.sprint = s.sprint && out.forward > 0 && !v.inWater();
            }
        }
        if (!out.look) lookAhead(v, out, s);
        return out;
    }

    private void parkour(View v, Out out, Step s, int sx, int sy, int sz) {
        double x = v.x(), z = v.z();
        int dx = Integer.signum(s.x - sx), dz = Integer.signum(s.z - sz);
        int dist = Math.max(Math.abs(s.x - sx), Math.abs(s.z - sz));
        float yaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        out.look = true;
        out.exact = true;
        out.yaw = yaw;
        out.pitch = 10.0F;
        // How far past the middle of the take-off block, along the jump.
        double along = (x - sx - 0.5D) * dx + (z - sz - 0.5D) * dz;
        double side = (x - sx - 0.5D) * dz - (z - sz - 0.5D) * dx;
        walk(v, out, s.x + 0.5D, s.z + 0.5D, 0.0D);
        out.sprint = s.sprint && out.forward > 0;
        // Line up before running at the edge.
        if (v.onGround() && Math.abs(side) > 0.25D && along < 0.2D) {
            walk(v, out, sx + 0.5D + dx * 0.3D, sz + 0.5D + dz * 0.3D, 0.0D);
            out.sprint = false;
            return;
        }
        double trigger = dist >= 4 ? 0.65D : s.y > sy ? 0.45D : 0.4D;
        if (v.onGround() && along >= trigger) out.jump = true;
    }

    /** True when a cell the move passes through has collision and isn't one the route breaks. */
    private static boolean blocked(View v, Step s, int sx, int sy, int sz) {
        switch (s.kind) {
            case Step.WALK, Step.DIAGONAL, Step.BRIDGE, Step.SWIM -> {
                return !v.open(s.x, s.y, s.z) || !v.open(s.x, s.y + 1, s.z);
            }
            case Step.ASCEND -> {
                return !v.open(s.x, s.y, s.z) || !v.open(s.x, s.y + 1, s.z);
            }
            case Step.DESCEND, Step.FALL -> {
                return !v.open(s.x, sy, s.z) || !v.open(s.x, sy + 1, s.z);
            }
            default -> {
                return false;
            }
        }
    }

    /** Stays on (or goes back to) the middle of this block. */
    private static void holdAt(View v, Out out, int bx, int bz, boolean sneak) {
        out.sneak = sneak;
        walk(v, out, bx + 0.5D, bz + 0.5D, 0.2D);
    }

    /** Presses the one of the eight key combinations that heads most nearly toward the point. */
    private static void walk(View v, Out out, double tx, double tz, double stopWithin) {
        double dx = tx - v.x(), dz = tz - v.z();
        if (dx * dx + dz * dz <= stopWithin * stopWithin) {
            out.forward = 0;
            out.left = 0;
            return;
        }
        float moveYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        float off = wrap(moveYaw - v.yaw());
        int k = Math.round(off / 45.0F);
        switch (k) {
            case 0 -> { out.forward = 1; out.left = 0; }
            case -1 -> { out.forward = 1; out.left = 1; }
            case -2 -> { out.forward = 0; out.left = 1; }
            case -3 -> { out.forward = -1; out.left = 1; }
            case 1 -> { out.forward = 1; out.left = -1; }
            case 2 -> { out.forward = 0; out.left = -1; }
            case 3 -> { out.forward = -1; out.left = -1; }
            default -> { out.forward = -1; out.left = 0; }
        }
    }

    /** Faces along the route: the end of this step, or the next one once this is nearly done. */
    private void lookAhead(View v, Out out, Step s) {
        Step at = s;
        if (index + 1 < route.size() && flat(v.x(), v.z(), s.x + 0.5D, s.z + 0.5D) < 1.5D) at = route.steps.get(index + 1);
        double dx = at.x + 0.5D - v.x(), dz = at.z + 0.5D - v.z();
        if (dx * dx + dz * dz < 0.04D) return;
        out.look = true;
        out.yaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        double dy = at.y - v.y();
        out.pitch = (float) Math.max(-30.0D, Math.min(45.0D, -Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0D / Math.PI + 5.0D));
    }

    private static void lookAt(Out out, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - (y + 1.62D), dz = tz - z;
        out.look = true;
        out.yaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        out.pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0D / Math.PI);
    }

    private static double flat(double x, double z, double tx, double tz) {
        double dx = tx - x, dz = tz - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static int floor(double d) {
        int i = (int) d;
        return d < i ? i - 1 : i;
    }

    public static float wrap(float deg) {
        float f = deg % 360.0F;
        if (f >= 180.0F) f -= 360.0F;
        if (f < -180.0F) f += 360.0F;
        return f;
    }
}
