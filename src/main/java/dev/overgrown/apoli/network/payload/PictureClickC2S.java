package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record PictureClickC2S(String picture, float x, float y, int button) {
    public static final int MAX_LENGTH = 256;
    public static final ResourceLocation CHANNEL = Apoli.id("picture_click");

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(picture, MAX_LENGTH);
        buf.writeFloat(x);
        buf.writeFloat(y);
        buf.writeByte(button);
    }

    public static PictureClickC2S read(FriendlyByteBuf buf) {
        return new PictureClickC2S(buf.readUtf(MAX_LENGTH), buf.readFloat(), buf.readFloat(), buf.readByte());
    }
}
