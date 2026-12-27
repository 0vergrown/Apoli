package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

public record BedlessSleepS2C(int entityId, @Nullable Direction facing) implements CustomPacketPayload {
    public static final Type<BedlessSleepS2C> TYPE = new Type<>(Apoli.id("bedless_sleep"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BedlessSleepS2C> STREAM_CODEC = StreamCodec.of(
        BedlessSleepS2C::write,
        BedlessSleepS2C::read);

    private static void write(RegistryFriendlyByteBuf buf, BedlessSleepS2C payload) {
        buf.writeVarInt(payload.entityId);
        buf.writeBoolean(payload.facing != null);
        if (payload.facing != null) buf.writeEnum(payload.facing);
    }

    private static BedlessSleepS2C read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        return new BedlessSleepS2C(entityId, buf.readBoolean() ? buf.readEnum(Direction.class) : null);
    }

    @Override
    public Type<BedlessSleepS2C> type() {
        return TYPE;
    }
}
