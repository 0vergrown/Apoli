package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record PictureUnchangedC2S(String picture) {
    public static final ResourceLocation CHANNEL = Apoli.id("picture_unchanged");

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(picture, PictureClickC2S.MAX_LENGTH);
    }

    public static PictureUnchangedC2S read(FriendlyByteBuf buf) {
        return new PictureUnchangedC2S(buf.readUtf(PictureClickC2S.MAX_LENGTH));
    }
}
