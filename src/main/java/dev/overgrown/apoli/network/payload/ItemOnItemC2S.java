package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record ItemOnItemC2S(int slot, boolean primary, ItemStack carried) implements CustomPacketPayload {
    public static final Type<ItemOnItemC2S> TYPE = new Type<>(Apoli.id("item_on_item"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ItemOnItemC2S> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ItemOnItemC2S::slot,
        ByteBufCodecs.BOOL, ItemOnItemC2S::primary,
        ItemStack.OPTIONAL_STREAM_CODEC, ItemOnItemC2S::carried,
        ItemOnItemC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
