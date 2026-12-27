package dev.overgrown.apoli.compat.backpack;

public interface LockableUpgrades {

    void apoli$lock(long slots, int until);

    long apoli$lockedSlots();

    int apoli$lockedUntil();
}
