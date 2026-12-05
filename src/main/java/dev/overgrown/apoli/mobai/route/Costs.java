package dev.overgrown.apoli.mobai.route;

/** Move costs in ticks, from how fast a player moves. */
public final class Costs {
    private Costs() {}

    public static final double WALK = 20.0D / 4.317D;
    public static final double SPRINT = 20.0D / 5.612D;
    public static final double SNEAK = 20.0D / 1.3D;
    public static final double SWIM = 20.0D / 2.2D;
    public static final double LADDER_UP = 20.0D / 2.35D;
    public static final double LADDER_DOWN = 20.0D / 3.0D;
    public static final double JUMP = 2.0D;
    public static final double PLACE = 20.0D;
    public static final double BREAK_EXTRA = 2.0D;
    public static final double FALL_PER_BLOCK = 1.5D;
    private static final double[] FALL = new double[257];

    static {
        // Ticks to fall n blocks from standing, as vanilla gravity and drag move a player.
        double y = 0, v = 0;
        int ticks = 0;
        for (int n = 1; n < FALL.length; n++) {
            while (y < n) {
                v = (v + 0.08D) * 0.98D;
                y += v;
                ticks++;
            }
            FALL[n] = ticks;
        }
    }

    public static double fall(int blocks) {
        return FALL[Math.max(0, Math.min(FALL.length - 1, blocks))];
    }
}
