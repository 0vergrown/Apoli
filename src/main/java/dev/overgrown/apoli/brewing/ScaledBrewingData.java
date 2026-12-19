package dev.overgrown.apoli.brewing;

import net.minecraft.world.inventory.ContainerData;

public record ScaledBrewingData(BrewingStandTimes times, ContainerData data) implements ContainerData {
    public static final int VANILLA_BREW_TIME = 400;
    public static final int VANILLA_FUEL = 20;

    @Override
    public int get(int index) {
        int value = data.get(index);
        if (value <= 0) return value;
        if (index == 0) return scale(value, times.apoli$totalBrewTime(), VANILLA_BREW_TIME);
        if (index == 1) return scale(value, times.apoli$totalFuel(), VANILLA_FUEL);
        return value;
    }

    @Override
    public void set(int index, int value) {
        data.set(index, value);
    }

    @Override
    public int getCount() {
        return data.getCount();
    }

    public static int scale(int value, int total, int vanilla) {
        if (total <= 0 || total == vanilla) return value;
        return Math.max(1, Math.min(vanilla, (int) Math.ceil((double) value * vanilla / total)));
    }
}
