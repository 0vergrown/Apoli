package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

public record GuiStateS2C(int containerId, Map<Integer, Double> values, Map<Integer, String> texts) implements CustomPacketPayload {
    public static final Type<GuiStateS2C> TYPE = new Type<>(Apoli.id("gui_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuiStateS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        GuiStateS2C::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(values.size());
        values.forEach((index, value) -> buf.writeVarInt(index).writeDouble(value));
        buf.writeVarInt(texts.size());
        texts.forEach((ordinal, text) -> buf.writeVarInt(ordinal).writeUtf(text));
    }

    public static GuiStateS2C read(FriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        Map<Integer, Double> values = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) values.put(buf.readVarInt(), buf.readDouble());
        Map<Integer, String> texts = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) texts.put(buf.readVarInt(), buf.readUtf());
        return new GuiStateS2C(containerId, values, texts);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
