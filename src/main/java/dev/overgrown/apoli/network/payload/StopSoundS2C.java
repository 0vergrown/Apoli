package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record StopSoundS2C(int entityId, double x, double y, double z, List<ResourceLocation> sounds,
                           @Nullable SoundSource source, int fadeOut) implements CustomPacketPayload {
    public static final Type<StopSoundS2C> TYPE = new Type<>(Apoli.id("stop_sound"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StopSoundS2C> STREAM_CODEC = StreamCodec.of(
        StopSoundS2C::write,
        StopSoundS2C::read);

    private static void write(RegistryFriendlyByteBuf buf, StopSoundS2C payload) {
        buf.writeVarInt(payload.entityId);
        buf.writeDouble(payload.x);
        buf.writeDouble(payload.y);
        buf.writeDouble(payload.z);
        buf.writeCollection(payload.sounds, FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(payload.source != null);
        if (payload.source != null) buf.writeEnum(payload.source);
        buf.writeVarInt(payload.fadeOut);
    }

    private static StopSoundS2C read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        List<ResourceLocation> sounds = buf.readList(FriendlyByteBuf::readResourceLocation);
        SoundSource source = buf.readBoolean() ? buf.readEnum(SoundSource.class) : null;
        int fadeOut = buf.readVarInt();
        return new StopSoundS2C(entityId, x, y, z, sounds, source, fadeOut);
    }

    @Override
    public Type<StopSoundS2C> type() {
        return TYPE;
    }
}
