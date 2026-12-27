package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record RotationS2C(@Nullable Float yaw, @Nullable Float pitch, boolean relative) {
    public static final ResourceLocation CHANNEL = Apoli.id("rotation");

    public void write(FriendlyByteBuf buf) {
        writeAngle(buf, yaw);
        writeAngle(buf, pitch);
        buf.writeBoolean(relative);
    }

    public static RotationS2C read(FriendlyByteBuf buf) {
        Float yaw = readAngle(buf);
        Float pitch = readAngle(buf);
        return new RotationS2C(yaw, pitch, buf.readBoolean());
    }

    private static void writeAngle(FriendlyByteBuf buf, @Nullable Float angle) {
        buf.writeBoolean(angle != null);
        if (angle != null) buf.writeFloat(angle);
    }

    private static @Nullable Float readAngle(FriendlyByteBuf buf) {
        return buf.readBoolean() ? buf.readFloat() : null;
    }
}
