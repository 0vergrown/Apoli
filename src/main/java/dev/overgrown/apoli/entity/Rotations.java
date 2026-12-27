package dev.overgrown.apoli.entity;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.network.payload.RotationS2C;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public final class Rotations {
    private Rotations() {}

    public static void modify(Entity entity, @Nullable Float yaw, @Nullable Float pitch, boolean relative) {
        if (yaw == null && pitch == null) return;
        apply(entity, yaw, pitch, relative);
        if (entity instanceof ServerPlayer player) ApoliNetwork.sendRotation(player, new RotationS2C(yaw, pitch, relative));
    }

    public static void apply(Entity entity, @Nullable Float yaw, @Nullable Float pitch, boolean relative) {
        if (yaw != null) {
            float turn = relative ? yaw : Mth.wrapDegrees(yaw - entity.getYRot());
            entity.setYRot(entity.getYRot() + turn);
            entity.setYHeadRot(entity.getYRot());
        }
        if (pitch != null) {
            entity.setXRot(Mth.clamp(relative ? entity.getXRot() + pitch : pitch, -90.0F, 90.0F));
        }
    }
}
