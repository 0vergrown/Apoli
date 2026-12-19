package dev.overgrown.apoli.brewing;

public interface BrewingStandTimes {
    int apoli$totalBrewTime();

    int apoli$totalFuel();

    float apoli$speedMultiplier();

    void apoli$setFuelTotals(int totalFuel, float speedMultiplier);

    void apoli$setTotalBrewTime(int totalBrewTime);
}
