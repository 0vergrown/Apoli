package dev.overgrown.apoli.access;

public interface KnownMovement {

    void apoli$recordMovement(double dx, double dy, double dz);

    double apoli$knownX();

    double apoli$knownY();

    double apoli$knownZ();

    long apoli$knownMovementTime();
}
