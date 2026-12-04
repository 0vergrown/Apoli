package dev.overgrown.apoli.compat.exposure.client;

import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record PictureView(Vec3 pos, float yaw, float pitch) {
    @Nullable
    private static PictureView active;
    private static IntSet hidden = IntSets.EMPTY_SET;

    @Nullable
    public static PictureView active() {
        return active;
    }

    public static boolean hides(int entityId) {
        return hidden.contains(entityId);
    }

    public static void begin(@Nullable PictureView view, IntSet hiddenEntities) {
        active = view;
        hidden = hiddenEntities;
    }

    public static void end() {
        active = null;
        hidden = IntSets.EMPTY_SET;
    }
}
