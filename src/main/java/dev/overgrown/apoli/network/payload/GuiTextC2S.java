package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public record GuiTextC2S(int containerId, int textBox, String text, boolean submitted) implements CustomPacketPayload {
    public static final Type<GuiTextC2S> TYPE = new Type<>(Apoli.id("gui_text"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuiTextC2S> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        GuiTextC2S::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(textBox);
        buf.writeUtf(text, GuiElement.TextBox.MAX_LENGTH);
        buf.writeBoolean(submitted);
    }

    public static GuiTextC2S read(FriendlyByteBuf buf) {
        return new GuiTextC2S(buf.readVarInt(), buf.readVarInt(), buf.readUtf(GuiElement.TextBox.MAX_LENGTH), buf.readBoolean());
    }

    public void handle(ServerPlayer player) {
        if (player.isSpectator() || !(player.containerMenu instanceof GuiMenu menu) || menu.containerId != containerId) return;
        if (!menu.stillValid(player)) return;
        menu.type(textBox, text, submitted);
        menu.broadcastChanges();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
