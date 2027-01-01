package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record HolderAnswersS2C(int entityId, boolean startsOver, long[] ids, double[] values) {
    public static final ResourceLocation CHANNEL = Apoli.id("holder_answers");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeBoolean(startsOver);
        buf.writeVarInt(ids.length);
        for (int i = 0; i < ids.length; i++) {
            buf.writeLong(ids[i]);
            buf.writeDouble(values[i]);
        }
    }

    public static HolderAnswersS2C read(FriendlyByteBuf buf) {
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
}
