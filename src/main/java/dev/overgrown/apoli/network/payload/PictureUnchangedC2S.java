package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PictureUnchangedC2S(String picture) implements CustomPacketPayload {
    public static final Type<PictureUnchangedC2S> TYPE = new Type<>(Apoli.id("picture_unchanged"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PictureUnchangedC2S> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        PictureUnchangedC2S::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(picture, PictureClickC2S.MAX_LENGTH);
    }

    public static PictureUnchangedC2S read(FriendlyByteBuf buf) {
        return new PictureUnchangedC2S(buf.readUtf(PictureClickC2S.MAX_LENGTH));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
