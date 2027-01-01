package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.rope.RopeAnchor;
import dev.overgrown.apoli.rope.RopeLook;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record RopeCreateS2C(int id, RopeAnchor from, RopeAnchor to, double length, float maxLength,
                            RopeLook look, @Nullable UUID owner, boolean controllable)
    implements CustomPacketPayload {

    public static final Type<RopeCreateS2C> TYPE = new Type<>(Apoli.id("rope_create"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RopeCreateS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        RopeCreateS2C::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(id);
        from.write(buf);
        to.write(buf);
        buf.writeDouble(length);
        buf.writeFloat(maxLength);
        look.write(buf);
        buf.writeBoolean(owner != null);
        if (owner != null) buf.writeUUID(owner);
        buf.writeBoolean(controllable);
    }

    public static RopeCreateS2C read(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        RopeAnchor from = RopeAnchor.read(buf);
        RopeAnchor to = RopeAnchor.read(buf);
        double length = buf.readDouble();
        float maxLength = buf.readFloat();
        RopeLook look = RopeLook.read(buf);
        UUID owner = buf.readBoolean() ? buf.readUUID() : null;
        boolean controllable = buf.readBoolean();
        return new RopeCreateS2C(id, from, to, length, maxLength, look, owner, controllable);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
