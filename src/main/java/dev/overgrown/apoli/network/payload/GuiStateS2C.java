package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public record GuiStateS2C(int containerId, Map<Integer, Double> values, Map<Integer, String> texts,
                          Map<String, Component> strings) {
    public static final ResourceLocation CHANNEL = Apoli.id("gui_state");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(values.size());
        values.forEach((index, value) -> buf.writeVarInt(index).writeDouble(value));
        buf.writeVarInt(texts.size());
        texts.forEach((ordinal, text) -> buf.writeVarInt(ordinal).writeUtf(text));
        buf.writeMap(strings, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeComponent);
    }

    public static GuiStateS2C read(FriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        Map<Integer, Double> values = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) values.put(buf.readVarInt(), buf.readDouble());
        Map<Integer, String> texts = new HashMap<>();
        for (int left = buf.readVarInt(); left > 0; left--) texts.put(buf.readVarInt(), buf.readUtf());
        Map<String, Component> strings = buf.readMap(HashMap::new, FriendlyByteBuf::readUtf, FriendlyByteBuf::readComponent);
        return new GuiStateS2C(containerId, values, texts, strings);
    }
}
