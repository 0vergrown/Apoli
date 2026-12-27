package dev.overgrown.apoli.attribution;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record DamageShare(ResourceLocation power, float amount, boolean dealt) {
    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(power);
        buf.writeFloat(amount);
        buf.writeBoolean(dealt);
    }

    public static DamageShare read(FriendlyByteBuf buf) {
        return new DamageShare(buf.readResourceLocation(), buf.readFloat(), buf.readBoolean());
    }
}
