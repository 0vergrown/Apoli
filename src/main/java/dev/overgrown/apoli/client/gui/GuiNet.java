package dev.overgrown.apoli.client.gui;

import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.network.payload.GuiSliderC2S;
import dev.overgrown.apoli.network.payload.GuiStateS2C;
import dev.overgrown.apoli.network.payload.GuiTextC2S;
import dev.overgrown.apoli.strings.client.ClientGuiStrings;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;

@Environment(EnvType.CLIENT)
public final class GuiNet {
    private GuiNet() {}

    public static void text(int containerId, int textBox, String text, boolean submitted) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new GuiTextC2S(containerId, textBox, text, submitted).write(buf);
        ClientPlayNetworking.send(GuiTextC2S.CHANNEL, buf);
    }

    public static void applyState(GuiStateS2C state) {
        if (!state.strings().isEmpty()) ClientGuiStrings.receive(state.containerId(), state.strings());
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !(minecraft.player.containerMenu instanceof GuiMenu menu)) return;
        if (menu.containerId == state.containerId()) menu.applyState(state);
    }

    public static void slider(int containerId, int slider, double value, boolean released) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new GuiSliderC2S(containerId, slider, value, released).write(buf);
        ClientPlayNetworking.send(GuiSliderC2S.CHANNEL, buf);
    }
}
