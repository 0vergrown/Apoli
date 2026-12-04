package dev.overgrown.apoli.tick;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.compat.carpet.CarpetTickRate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public final class TickRateVanilla {
    public static final boolean SUPPORTED = CarpetTickRate.AVAILABLE;

    private static boolean warned;

    private TickRateVanilla() {}

    public static int rate(@Nullable MinecraftServer server) {
        return Math.max(1, Math.round(exactRate(server)));
    }

    public static float exactRate(@Nullable MinecraftServer server) {
        return server == null || !SUPPORTED ? 20.0F : CarpetTickRate.rate(server);
    }

    public static void setRate(MinecraftServer server, float rate) {
        if (!SUPPORTED) {
            warnUnsupported();
            return;
        }
        float clamped = Mth.clamp(rate, 1.0F, TickRates.MAX_RATE);
        if (Math.abs(CarpetTickRate.rate(server) - clamped) < 1.0E-4F) return;
        CarpetTickRate.setRate(server, clamped);
    }

    public static void setFrozen(MinecraftServer server, boolean frozen) {
        if (!SUPPORTED) {
            warnUnsupported();
            return;
        }
        if (CarpetTickRate.frozen(server) == frozen) return;
        CarpetTickRate.setFrozen(server, frozen);
    }

    public static void step(MinecraftServer server, int ticks) {
        if (!SUPPORTED) {
            warnUnsupported();
            return;
        }
        CarpetTickRate.step(server, ticks);
    }

    public static void sprint(MinecraftServer server, int ticks) {
        if (!SUPPORTED) {
            warnUnsupported();
            return;
        }
        CarpetTickRate.sprint(server, ticks);
    }

    public static boolean frozen(@Nullable MinecraftServer server) {
        return server != null && SUPPORTED && CarpetTickRate.frozen(server);
    }

    public static boolean sprinting(@Nullable MinecraftServer server) {
        return server != null && SUPPORTED && CarpetTickRate.sprinting(server);
    }

    public static boolean stepping(@Nullable MinecraftServer server) {
        return server != null && SUPPORTED && CarpetTickRate.stepping(server);
    }

    private static void warnUnsupported() {
        if (warned) return;
        warned = true;
        Apoli.LOGGER.warn("[Apoli] apoli:tick_rate with scope 'server' needs a server tick manager, which "
            + "Minecraft 1.20.1 does not have. Install Carpet to use it, or use scope 'dimension'. This is logged once.");
    }
}
