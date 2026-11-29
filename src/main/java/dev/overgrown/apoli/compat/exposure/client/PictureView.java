package dev.overgrown.apoli.compat.exposure.client;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public record PictureView(Vec3 pos, float yaw, float pitch) {
    @Nullable
    private static PictureView active;
    private static Set<Integer> hidden = Set.of();

    @Nullable
    public static PictureView active() {
        return active;
    }

    public static boolean hides(int entityId) {
        return hidden.contains(entityId);
    }

    public static void begin(@Nullable PictureView view, Set<Integer> hiddenEntities) {
        active = view;
        hidden = hiddenEntities;
    }

    public static void end() {
        active = null;
        hidden = Set.of();
    }
}
