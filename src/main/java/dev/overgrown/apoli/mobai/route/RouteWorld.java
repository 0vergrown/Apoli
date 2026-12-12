package dev.overgrown.apoli.mobai.route;

public interface RouteWorld {
    int PASS = 1;
    int FLOOR = 1 << 1;
    int WATER = 1 << 2;
    int LAVA = 1 << 3;
    int CLIMB = 1 << 4;
    int DANGER = 1 << 5;
    int FALLS = 1 << 6;
    int REPLACEABLE = 1 << 7;
    int OPENABLE = 1 << 8;
    int TALL = 1 << 9;
    int UNKNOWN = 1 << 10;

    int flags(int x, int y, int z);

    float breakTicks(int x, int y, int z);

    float penalty(int x, int y, int z);
}
