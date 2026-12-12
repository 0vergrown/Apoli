package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record CarriedItemS2C(ItemStack stack) implements CustomPacketPayload {
    public static final Type<CarriedItemS2C> TYPE = new Type<>(Apoli.id("carried_item"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CarriedItemS2C> STREAM_CODEC = StreamCodec.composite(
        ItemStack.OPTIONAL_STREAM_CODEC, CarriedItemS2C::stack,
        CarriedItemS2C::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
