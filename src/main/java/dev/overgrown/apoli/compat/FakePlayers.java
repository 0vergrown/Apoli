package dev.overgrown.apoli.compat;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public final class FakePlayers {

    private static final Class<?> CARPET_BOT = ModCompat.CARPET ? find("carpet.patches.EntityPlayerMPFake") : null;

    private FakePlayers() {}

    public static boolean isBot(@Nullable Entity entity) {
        return entity instanceof FakePlayer || isCarpetBot(entity);
    }

    public static ServerPlayer standIn(ServerLevel level) {
        return FakePlayer.get(level);
    }

    public static boolean isCarpetBot(@Nullable Entity entity) {
        return CARPET_BOT != null && CARPET_BOT.isInstance(entity);
    }

    private static @Nullable Class<?> find(String name) {
        try {
            return Class.forName(name, false, FakePlayers.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
