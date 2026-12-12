package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

public record GuiStringsPayload(int containerId, Map<String, Component> values) implements CustomPacketPayload {
    public static final Type<GuiStringsPayload> TYPE = new Type<>(Apoli.id("gui_strings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuiStringsPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, GuiStringsPayload::containerId,
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ComponentSerialization.STREAM_CODEC), GuiStringsPayload::values,
        GuiStringsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
