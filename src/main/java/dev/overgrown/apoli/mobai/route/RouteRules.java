package dev.overgrown.apoli.mobai.route;

/** What a route may do. */
public final class RouteRules {
    public boolean breakBlocks;
    public boolean placeBlocks;
    public boolean parkour = true;
    public boolean sprint = true;
    public boolean diagonal = true;
    public boolean swim = true;
    /** Highest drop onto ground, in blocks. */
    public int maxFall = 3;
    /** Highest drop into water. */
    public int maxFallWater = 64;
    /** Blocks the player has to place. */
    public int throwaway;
    /** Breaking anything slower than this (in ticks) is never planned. */
    public float maxBreakTicks = 200.0F;
    /** Nodes searched before settling for the closest point. */
    public int maxNodes = 12000;
    /** Set by the search: it used up {@link #maxNodes}. */
    public boolean exhausted;

    public RouteRules copy() {
        RouteRules r = new RouteRules();
        r.breakBlocks = breakBlocks;
        r.placeBlocks = placeBlocks;
        r.parkour = parkour;
        r.sprint = sprint;
        r.diagonal = diagonal;
        r.swim = swim;
        r.maxFall = maxFall;
        r.maxFallWater = maxFallWater;
        r.throwaway = throwaway;
        r.maxBreakTicks = maxBreakTicks;
        r.maxNodes = maxNodes;
        return r;
    }

    public boolean canPlace() {
        return placeBlocks && throwaway > 0;
    }
}
