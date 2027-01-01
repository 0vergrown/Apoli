package dev.overgrown.apoli.compat.replay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class PacketTimes {
    private static final int MILLIS_PER_TICK = 50;

    private static volatile int target;
    private static volatile int told = -1;
    private static int reached;
    private static double ticks;

    private PacketTimes() {}

    public static void aim(int millis) {
        target = millis;
    }

    public static void sendAtOnce(int millis) {
        int next = Math.min(millis, target);
        tell(next, target - next, true);
    }

    public static void send(int millis, boolean hurries) {
        tell(millis, hurries ? Math.max(0, target - millis) : 0, false);
    }

    private static void tell(int millis, int ahead, boolean still) {
        if (millis / MILLIS_PER_TICK == told) return;
        told = millis / MILLIS_PER_TICK;
        Minecraft.getInstance().execute(() -> reach(millis, ahead, still));
    }

    private static void reach(int millis, int ahead, boolean still) {
        ClientLevel level = Minecraft.getInstance().level;
        double each = level == null ? MILLIS_PER_TICK : level.tickRateManager().millisecondsPerTick();
        if (millis < reached) ticks = (double) millis / MILLIS_PER_TICK;
        else ticks += (millis - reached) / each;
        reached = millis;
        ReplayProgress.at((long) ticks, (int) (ahead / each), still);
    }
}
