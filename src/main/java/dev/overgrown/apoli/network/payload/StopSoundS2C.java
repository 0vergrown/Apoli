package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record StopSoundS2C(int entityId, double x, double y, double z, List<ResourceLocation> sounds,
                           @Nullable SoundSource source, int fadeOut) {
    public static final ResourceLocation CHANNEL = Apoli.id("stop_sound");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeCollection(sounds, FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(source != null);
        if (source != null) buf.writeEnum(source);
        buf.writeVarInt(fadeOut);
    }

    public static StopSoundS2C read(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        List<ResourceLocation> sounds = buf.readList(FriendlyByteBuf::readResourceLocation);
        SoundSource source = buf.readBoolean() ? buf.readEnum(SoundSource.class) : null;
        int fadeOut = buf.readVarInt();
        return new StopSoundS2C(entityId, x, y, z, sounds, source, fadeOut);
    }
}
