package dev.overgrown.apoli.mobai.route;

/**
 * What the route finder needs to know about the world, one block at a time. Plain Java so the same finder runs on
 * both loaders; each loader answers it from its own level.
 */
public interface RouteWorld {
    /** Nothing in the way: air, plants, open doors, carpets. */
    int PASS = 1;
    /** Can be stood on top of. */
    int FLOOR = 1 << 1;
    int WATER = 1 << 2;
    int LAVA = 1 << 3;
    /** Ladders, vines and other climbables. */
    int CLIMB = 1 << 4;
    /** Hurts or traps: fire, cactus, magma, berry bushes, powder snow, cobwebs, wither roses. */
    int DANGER = 1 << 5;
    /** Falls when unsupported (sand, gravel). */
    int FALLS = 1 << 6;
    /** A block can be placed here (air, water, grass, snow layers). */
    int REPLACEABLE = 1 << 7;
    /** A door or gate the player can open. Counted as passable. */
    int OPENABLE = 1 << 8;
    /** Taller than a block (fences, walls): can't be stepped onto. */
    int TALL = 1 << 9;
    /** Not loaded, or outside the world. */
    int UNKNOWN = 1 << 10;

    int flags(int x, int y, int z);

    /** Ticks to break with the best tool the player has, or a negative number when it may not be broken. */
    float breakTicks(int x, int y, int z);

    /** Extra cost of standing here (apoli:mob_pathing avoid rules); negative means never. */
    float penalty(int x, int y, int z);
}
