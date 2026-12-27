package dev.overgrown.apoli.compat.forge;

public final class ForgeRuntime {
    public static final boolean PRESENT = has("net/minecraftforge/common/ForgeHooks.class") && !has("net/minecraft/class_1297.class");

    private ForgeRuntime() {}

    private static boolean has(String path) {
        return ForgeRuntime.class.getClassLoader().getResource(path) != null;
    }
}
