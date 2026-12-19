package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

public record GuiStateS2C(int containerId, Map<Integer, Double> values, Map<Integer, String> texts,
                          Map<String, Component> strings) implements CustomPacketPayload {
    public static final Type<GuiStateS2C> TYPE = new Type<>(Apoli.id("gui_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuiStateS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        GuiStateS2C::read);

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(values.size());
        values.forEach((index, value) -> buf.writeVarInt(index).writeDouble(value));
        buf.writeVarInt(texts.size());
        texts.forEach((ordinal, text) -> buf.writeVarInt(ordinal).writeUtf(text));
        buf.writeVarInt(strings.size());
        strings.forEach((source, value) -> {
            buf.writeUtf(source);
            ComponentSerialization.STREAM_CODEC.encode(buf, value);
        });
    }

    public static GuiStateS2C read(RegistryFriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        Map<Integer, Double> values = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) values.put(buf.readVarInt(), buf.readDouble());
        Map<Integer, String> texts = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) texts.put(buf.readVarInt(), buf.readUtf());
        Map<String, Component> strings = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) strings.put(buf.readUtf(), ComponentSerialization.STREAM_CODEC.decode(buf));
        return new GuiStateS2C(containerId, values, texts, strings);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
