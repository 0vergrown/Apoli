package dev.overgrown.apoli.compat.carpet;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.compat.ModCompat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class CarpetTickRate {

    public static final boolean AVAILABLE;

    private static final int PLAYER_GRACE = 2;

    private static final MethodHandle MANAGER;
    private static final MethodHandle RATE;
    private static final MethodHandle SET_RATE;
    private static final MethodHandle PAUSED;
    private static final MethodHandle SET_FROZEN;
    private static final MethodHandle STEP;
    private static final MethodHandle TIMEOUT;
    private static final MethodHandle WARP;
    private static final MethodHandle WARPING;

    private static boolean failed;

    static {
        MethodHandle manager = null;
        MethodHandle rate = null;
        MethodHandle setRate = null;
        MethodHandle paused = null;
        MethodHandle setFrozen = null;
        MethodHandle step = null;
        MethodHandle timeout = null;
        MethodHandle warp = null;
        MethodHandle warping = null;
        boolean available = false;
        if (ModCompat.CARPET) {
            try {
                ClassLoader loader = CarpetTickRate.class.getClassLoader();
                Class<?> holder = Class.forName("carpet.fakes.MinecraftServerInterface", false, loader);
                Class<?> type = Class.forName("carpet.helpers.ServerTickRateManager", false, loader);
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                manager = lookup.findVirtual(holder, "getTickRateManager", MethodType.methodType(type))
                    .asType(MethodType.methodType(Object.class, MinecraftServer.class));
                rate = lookup.findVirtual(type, "tickrate", MethodType.methodType(float.class))
                    .asType(MethodType.methodType(float.class, Object.class));
                setRate = lookup.findVirtual(type, "setTickRate", MethodType.methodType(void.class, float.class, boolean.class))
                    .asType(MethodType.methodType(void.class, Object.class, float.class, boolean.class));
                paused = lookup.findVirtual(type, "gameIsPaused", MethodType.methodType(boolean.class))
                    .asType(MethodType.methodType(boolean.class, Object.class));
                setFrozen = lookup.findVirtual(type, "setFrozenState", MethodType.methodType(void.class, boolean.class, boolean.class))
                    .asType(MethodType.methodType(void.class, Object.class, boolean.class, boolean.class));
                step = lookup.findVirtual(type, "stepGameIfPaused", MethodType.methodType(void.class, int.class))
                    .asType(MethodType.methodType(void.class, Object.class, int.class));
                timeout = lookup.findVirtual(type, "getPlayerActiveTimeout", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
                warp = lookup.findVirtual(type, "requestGameToWarpSpeed", MethodType.methodType(Component.class,
                        ServerPlayer.class, int.class, String.class, CommandSourceStack.class))
                    .asType(MethodType.methodType(Component.class, Object.class, ServerPlayer.class, int.class,
                        String.class, CommandSourceStack.class));
                warping = lookup.findVirtual(type, "isInWarpSpeed", MethodType.methodType(boolean.class))
                    .asType(MethodType.methodType(boolean.class, Object.class));
                available = true;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                Apoli.LOGGER.warn("[Apoli] Carpet is installed but its tick manager was not found ({}). "
                    + "apoli:tick_rate with scope 'server' stays unavailable.", e.toString());
            }
        }
        MANAGER = manager;
        RATE = rate;
        SET_RATE = setRate;
        PAUSED = paused;
        SET_FROZEN = setFrozen;
        STEP = step;
        TIMEOUT = timeout;
        WARP = warp;
        WARPING = warping;
        AVAILABLE = available;
    }

    private CarpetTickRate() {}

    public static float rate(MinecraftServer server) {
        try {
            return (float) RATE.invokeExact((Object) MANAGER.invokeExact(server));
        } catch (Throwable e) {
            fail(e);
            return 20.0F;
        }
    }

    public static void setRate(MinecraftServer server, float rate) {
        try {
            SET_RATE.invokeExact((Object) MANAGER.invokeExact(server), rate, true);
        } catch (Throwable e) {
            fail(e);
        }
    }

    public static boolean frozen(MinecraftServer server) {
        try {
            return (boolean) PAUSED.invokeExact((Object) MANAGER.invokeExact(server));
        } catch (Throwable e) {
            fail(e);
            return false;
        }
    }

    public static void setFrozen(MinecraftServer server, boolean frozen) {
        try {
            SET_FROZEN.invokeExact((Object) MANAGER.invokeExact(server), frozen, false);
        } catch (Throwable e) {
            fail(e);
        }
    }

    public static void step(MinecraftServer server, int ticks) {
        try {
            STEP.invokeExact((Object) MANAGER.invokeExact(server), Math.max(0, ticks));
        } catch (Throwable e) {
            fail(e);
        }
    }

    public static boolean stepping(MinecraftServer server) {
        try {
            Object manager = (Object) MANAGER.invokeExact(server);
            return (boolean) PAUSED.invokeExact(manager) && (int) TIMEOUT.invokeExact(manager) > PLAYER_GRACE;
        } catch (Throwable e) {
            fail(e);
            return false;
        }
    }

    public static void sprint(MinecraftServer server, int ticks) {
        try {
            Component ignored = (Component) WARP.invokeExact((Object) MANAGER.invokeExact(server),
                (ServerPlayer) null, Math.max(0, ticks), (String) null, (CommandSourceStack) null);
        } catch (Throwable e) {
            fail(e);
        }
    }

    public static boolean sprinting(MinecraftServer server) {
        try {
            return (boolean) WARPING.invokeExact((Object) MANAGER.invokeExact(server));
        } catch (Throwable e) {
            fail(e);
            return false;
        }
    }

    private static void fail(Throwable e) {
        if (failed) return;
        failed = true;
        Apoli.LOGGER.error("[Apoli] Calling Carpet's tick manager failed; server tick rates may be off.", e);
    }
}
