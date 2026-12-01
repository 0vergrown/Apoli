package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

// The server added rounds to the Point Blank gun in the player's hand. Point Blank's client keeps its own count and
// would only notice a few seconds later.
public record GunAmmoS2C(UUID gun, int added) implements CustomPacketPayload {
    public static final Type<GunAmmoS2C> TYPE = new Type<>(Apoli.id("gun_ammo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GunAmmoS2C> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, GunAmmoS2C::gun,
        ByteBufCodecs.VAR_INT, GunAmmoS2C::added,
        GunAmmoS2C::new);

    public static void send(ServerPlayer player, UUID gun, int added) {
        if (player.connection != null && ServerPlayNetworking.canSend(player, TYPE)) ServerPlayNetworking.send(player, new GunAmmoS2C(gun, added));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
