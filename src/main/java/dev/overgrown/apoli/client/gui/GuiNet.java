package dev.overgrown.apoli.client.gui;

import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.network.payload.GuiSliderC2S;
import dev.overgrown.apoli.network.payload.GuiStateS2C;
import dev.overgrown.apoli.strings.client.ClientGuiStrings;
import dev.overgrown.apoli.network.payload.GuiTextC2S;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

@Environment(EnvType.CLIENT)
public final class GuiNet {
    private GuiNet() {}

    public static void text(int containerId, int textBox, String text, boolean submitted) {
        ClientPlayNetworking.send(new GuiTextC2S(containerId, textBox, text, submitted));
    }

    public static void applyState(GuiStateS2C state) {
        if (!state.strings().isEmpty()) ClientGuiStrings.receive(state.containerId(), state.strings());
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !(minecraft.player.containerMenu instanceof GuiMenu menu)) return;
        if (menu.containerId == state.containerId()) menu.applyState(state);
    }

    public static void slider(int containerId, int slider, double value, boolean released) {
        ClientPlayNetworking.send(new GuiSliderC2S(containerId, slider, value, released));
    }
}
