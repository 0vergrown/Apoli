package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.IconData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public record ShowToastS2C(Component title, Component description, ResourceLocation texture, IconData icon,
                           int duration) {
    public static final ResourceLocation DEFAULT_TEXTURE = new ResourceLocation("toast/advancement");
    public static final ResourceLocation CHANNEL = Apoli.id("show_toast");

    public void write(FriendlyByteBuf buf) {
        buf.writeComponent(title);
        buf.writeComponent(description);
        buf.writeResourceLocation(texture);
        icon.write(buf);
        buf.writeVarInt(duration);
    }

    public static ShowToastS2C read(FriendlyByteBuf buf) {
        Component title = buf.readComponent();
        Component description = buf.readComponent();
        ResourceLocation texture = buf.readResourceLocation();
        IconData icon = IconData.read(buf);
        int duration = buf.readVarInt();
        return new ShowToastS2C(title, description, texture, icon, duration);
    }
}
