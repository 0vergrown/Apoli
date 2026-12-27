package dev.overgrown.apoli.mobai;

public interface ReplaceableAi {
    int ACTIONS = 1;
    int LOOKING = 2;
    int TARGETS = 4;

    void replaceAi(int parts);
}
