package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.data.IconData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ShowToastS2C(Component title, Component description, ResourceLocation texture, IconData icon,
                           int duration) implements CustomPacketPayload {
    public static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.withDefaultNamespace("toast/advancement");
    public static final Type<ShowToastS2C> TYPE = new Type<>(Apoli.id("show_toast"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShowToastS2C> STREAM_CODEC = StreamCodec.of(
        ShowToastS2C::write,
        ShowToastS2C::read);

    private static void write(RegistryFriendlyByteBuf buf, ShowToastS2C payload) {
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, payload.title);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, payload.description);
        buf.writeResourceLocation(payload.texture);
        payload.icon.write(buf);
        buf.writeVarInt(payload.duration);
    }

    private static ShowToastS2C read(RegistryFriendlyByteBuf buf) {
        Component title = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        Component description = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        ResourceLocation texture = buf.readResourceLocation();
        IconData icon = IconData.read(buf);
        int duration = buf.readVarInt();
        return new ShowToastS2C(title, description, texture, icon, duration);
    }

    @Override
    public Type<ShowToastS2C> type() {
        return TYPE;
    }
}
