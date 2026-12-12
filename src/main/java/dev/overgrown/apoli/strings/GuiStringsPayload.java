package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public record GuiStringsPayload(int containerId, Map<String, Component> values) {
    public static final ResourceLocation CHANNEL = Apoli.id("gui_strings");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeMap(values, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeComponent);
    }

    public static GuiStringsPayload read(FriendlyByteBuf buf) {
        return new GuiStringsPayload(buf.readVarInt(), buf.readMap(HashMap::new, FriendlyByteBuf::readUtf, FriendlyByteBuf::readComponent));
    }
}
