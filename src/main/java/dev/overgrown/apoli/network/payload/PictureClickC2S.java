package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PictureClickC2S(String picture, float x, float y, int button) implements CustomPacketPayload {
    public static final int MAX_LENGTH = 256;
    public static final Type<PictureClickC2S> TYPE = new Type<>(Apoli.id("picture_click"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PictureClickC2S> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        PictureClickC2S::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(picture, MAX_LENGTH);
        buf.writeFloat(x);
        buf.writeFloat(y);
        buf.writeByte(button);
    }

    public static PictureClickC2S read(FriendlyByteBuf buf) {
        return new PictureClickC2S(buf.readUtf(MAX_LENGTH), buf.readFloat(), buf.readFloat(), buf.readByte());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
