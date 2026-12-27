package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record BedlessSleepS2C(int entityId, @Nullable Direction facing) {
    public static final ResourceLocation CHANNEL = Apoli.id("bedless_sleep");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeBoolean(facing != null);
        if (facing != null) buf.writeEnum(facing);
    }

    public static BedlessSleepS2C read(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        return new BedlessSleepS2C(entityId, buf.readBoolean() ? buf.readEnum(Direction.class) : null);
    }
}
