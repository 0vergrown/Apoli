package dev.overgrown.apoli.client.gui;

import dev.overgrown.apoli.gui.GuiMenu;
import dev.overgrown.apoli.network.payload.GuiSliderC2S;
import dev.overgrown.apoli.network.payload.GuiStateS2C;
import dev.overgrown.apoli.network.payload.GuiTextC2S;
import dev.overgrown.apoli.strings.client.ClientGuiStrings;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

@OnlyIn(Dist.CLIENT)
public final class GuiNet {
    private GuiNet() {}

    public static void text(int containerId, int textBox, String text, boolean submitted) {
        PacketDistributor.sendToServer(new GuiTextC2S(containerId, textBox, text, submitted));
    }

    public static void applyState(GuiStateS2C state) {
        if (!state.strings().isEmpty()) ClientGuiStrings.receive(state.containerId(), state.strings());
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !(minecraft.player.containerMenu instanceof GuiMenu menu)) return;
        if (menu.containerId == state.containerId()) menu.applyState(state);
    }

    public static void slider(int containerId, int slider, double value, boolean released) {
        PacketDistributor.sendToServer(new GuiSliderC2S(containerId, slider, value, released));
    }
}
