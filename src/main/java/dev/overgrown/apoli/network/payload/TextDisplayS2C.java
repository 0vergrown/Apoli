package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.TextBar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TextDisplayS2C(long place, TextBar bar, int x, int y, int z, Component text,
                             int fadeIn, int stay, int fadeOut) implements CustomPacketPayload {
    public static final Type<TextDisplayS2C> TYPE = new Type<>(Apoli.id("text_display"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TextDisplayS2C> STREAM_CODEC = StreamCodec.of(
        TextDisplayS2C::write,
        TextDisplayS2C::read);

    private static void write(RegistryFriendlyByteBuf buf, TextDisplayS2C payload) {
        buf.writeLong(payload.place);
        buf.writeByte(payload.bar.ordinal());
        buf.writeShort(payload.x);
        buf.writeShort(payload.y);
        buf.writeShort(payload.z);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, payload.text);
        buf.writeVarInt(payload.fadeIn);
        buf.writeVarInt(payload.stay);
        buf.writeVarInt(payload.fadeOut);
    }

    private static TextDisplayS2C read(RegistryFriendlyByteBuf buf) {
        long place = buf.readLong();
        TextBar bar = TextBar.VALUES[Math.floorMod(buf.readByte(), TextBar.VALUES.length)];
        int x = buf.readShort();
        int y = buf.readShort();
        int z = buf.readShort();
        Component text = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        int fadeIn = buf.readVarInt();
        int stay = buf.readVarInt();
        int fadeOut = buf.readVarInt();
        return new TextDisplayS2C(place, bar, x, y, z, text, fadeIn, stay, fadeOut);
    }

    @Override
    public Type<TextDisplayS2C> type() {
        return TYPE;
    }
}
