package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record BackpackStateS2C(int entityId, float fill, List<Held> held) {
    public static final ResourceLocation CHANNEL = Apoli.id("backpack_state");

    public record Held(ResourceLocation power, boolean worn, boolean active, ItemStack stack) {}

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeFloat(fill);
        buf.writeVarInt(held.size());
        for (Held one : held) {
            buf.writeResourceLocation(one.power());
            buf.writeBoolean(one.worn());
            buf.writeBoolean(one.active());
            buf.writeItem(one.stack());
        }
    }

    public static BackpackStateS2C read(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        float fill = buf.readFloat();
        int count = buf.readVarInt();
        List<Held> held = new ArrayList<>(Math.min(count, 16));
        for (int i = 0; i < count; i++) {
            held.add(new Held(buf.readResourceLocation(), buf.readBoolean(), buf.readBoolean(), buf.readItem()));
        }
        return new BackpackStateS2C(entityId, fill, held);
    }
}
