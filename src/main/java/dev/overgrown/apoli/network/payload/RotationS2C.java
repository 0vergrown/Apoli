package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

public record RotationS2C(@Nullable Float yaw, @Nullable Float pitch, boolean relative) implements CustomPacketPayload {
    public static final Type<RotationS2C> TYPE = new Type<>(Apoli.id("rotation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RotationS2C> STREAM_CODEC = StreamCodec.of(
        RotationS2C::write,
        RotationS2C::read);

    private static void write(RegistryFriendlyByteBuf buf, RotationS2C payload) {
        writeAngle(buf, payload.yaw);
        writeAngle(buf, payload.pitch);
        buf.writeBoolean(payload.relative);
    }

    private static RotationS2C read(RegistryFriendlyByteBuf buf) {
        Float yaw = readAngle(buf);
        Float pitch = readAngle(buf);
        return new RotationS2C(yaw, pitch, buf.readBoolean());
    }

    private static void writeAngle(RegistryFriendlyByteBuf buf, @Nullable Float angle) {
        buf.writeBoolean(angle != null);
        if (angle != null) buf.writeFloat(angle);
    }

    private static @Nullable Float readAngle(RegistryFriendlyByteBuf buf) {
        return buf.readBoolean() ? buf.readFloat() : null;
    }

    @Override
    public Type<RotationS2C> type() {
        return TYPE;
    }
}
