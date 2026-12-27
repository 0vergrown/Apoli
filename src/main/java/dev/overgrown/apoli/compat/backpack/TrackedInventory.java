package dev.overgrown.apoli.compat.backpack;

public interface TrackedInventory {

    int apoli$revision();

    double apoli$knownFill(long now);

    void apoli$rememberFill(double fill, long now);
}
