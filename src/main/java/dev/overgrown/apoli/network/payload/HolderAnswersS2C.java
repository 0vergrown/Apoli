package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record HolderAnswersS2C(int entityId, boolean startsOver, long[] ids, double[] values) implements CustomPacketPayload {
    public static final Type<HolderAnswersS2C> TYPE = new Type<>(Apoli.id("holder_answers"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HolderAnswersS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf), HolderAnswersS2C::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeBoolean(startsOver);
        buf.writeVarInt(ids.length);
        for (int i = 0; i < ids.length; i++) {
            buf.writeLong(ids[i]);
            buf.writeDouble(values[i]);
        }
    }

    private static HolderAnswersS2C read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        boolean startsOver = buf.readBoolean();
        int count = Math.min(buf.readVarInt(), buf.readableBytes() / 16);
        long[] ids = new long[count];
        double[] values = new double[count];
        for (int i = 0; i < count; i++) {
            ids[i] = buf.readLong();
            values[i] = buf.readDouble();
        }
        return new HolderAnswersS2C(entityId, startsOver, ids, values);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
