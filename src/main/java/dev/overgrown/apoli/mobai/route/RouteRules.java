package dev.overgrown.apoli.mobai.route;

public final class RouteRules {
    public boolean breakBlocks;
    public boolean placeBlocks;
    public boolean parkour = true;
    public boolean sprint = true;
    public boolean diagonal = true;
    public boolean swim = true;
    public int maxFall = 3;
    public int maxFallWater = 64;
    public int throwaway;
    public float maxBreakTicks = 200.0F;
    public int maxNodes = 12000;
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
