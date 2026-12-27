package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.attribution.DamageShare;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

public record DamagePowersS2C(int entityId, float damage, boolean fightOver, List<DamageShare> shares) implements CustomPacketPayload {
    public static final Type<DamagePowersS2C> TYPE = new Type<>(Apoli.id("damage_powers"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DamagePowersS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        DamagePowersS2C::read);

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeFloat(damage);
        buf.writeBoolean(fightOver);
        buf.writeCollection(shares, (out, share) -> share.write(out));
    }

    public static DamagePowersS2C read(FriendlyByteBuf buf) {
        return new DamagePowersS2C(buf.readVarInt(), buf.readFloat(), buf.readBoolean(), buf.readList(DamageShare::read));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
