package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record TriggerAnimationS2C(int entityId, @Nullable String trigger, @Nullable String controller,
                                  @Nullable ResourceLocation power, boolean stop) implements CustomPacketPayload {
    public static final Type<TriggerAnimationS2C> TYPE = new Type<>(Apoli.id("trigger_animation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerAnimationS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        TriggerAnimationS2C::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeNullable(trigger, FriendlyByteBuf::writeUtf);
        buf.writeNullable(controller, FriendlyByteBuf::writeUtf);
        buf.writeNullable(power, FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(stop);
    }

    public static TriggerAnimationS2C read(FriendlyByteBuf buf) {
        return new TriggerAnimationS2C(
            buf.readVarInt(),
            buf.readNullable(FriendlyByteBuf::readUtf),
            buf.readNullable(FriendlyByteBuf::readUtf),
            buf.readNullable(FriendlyByteBuf::readResourceLocation),
            buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
