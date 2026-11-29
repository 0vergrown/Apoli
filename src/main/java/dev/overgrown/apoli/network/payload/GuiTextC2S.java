package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.gui.GuiElement;
import dev.overgrown.apoli.gui.GuiMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record GuiTextC2S(int containerId, int textBox, String text, boolean submitted) {
    public static final ResourceLocation CHANNEL = Apoli.id("gui_text");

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
}
