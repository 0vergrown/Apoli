package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

// The server added rounds to the Point Blank gun in the player's hand. Point Blank's client keeps its own count and
// would only notice a few seconds later.
public record GunAmmoS2C(UUID gun, int added) {
    public static final ResourceLocation CHANNEL = Apoli.id("gun_ammo");

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(gun);
        buf.writeVarInt(added);
    }

    public static GunAmmoS2C read(FriendlyByteBuf buf) {
        return new GunAmmoS2C(buf.readUUID(), buf.readVarInt());
    }

    public static void send(ServerPlayer player, UUID gun, int added) {
        if (player.connection == null) return;
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new GunAmmoS2C(gun, added).write(buf);
        ServerPlayNetworking.send(player, CHANNEL, buf);
    }
}
