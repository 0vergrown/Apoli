package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.attribution.DamageShare;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record DamagePowersS2C(int entityId, float damage, boolean fightOver, List<DamageShare> shares) {
    public static final ResourceLocation CHANNEL = Apoli.id("damage_powers");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeFloat(damage);
        buf.writeBoolean(fightOver);
        buf.writeCollection(shares, (out, share) -> share.write(out));
    }

    public static DamagePowersS2C read(FriendlyByteBuf buf) {
        return new DamagePowersS2C(buf.readVarInt(), buf.readFloat(), buf.readBoolean(), buf.readList(DamageShare::read));
    }
}
