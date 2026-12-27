package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public record BackpackStateS2C(int entityId, float fill, List<Held> held) implements CustomPacketPayload {
    public static final Type<BackpackStateS2C> TYPE = new Type<>(Apoli.id("backpack_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BackpackStateS2C> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> payload.write(buf),
        BackpackStateS2C::read);

    public record Held(ResourceLocation power, boolean worn, boolean active, ItemStack stack) {}

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeFloat(fill);
        buf.writeVarInt(held.size());
        for (Held one : held) {
            buf.writeResourceLocation(one.power());
            buf.writeBoolean(one.worn());
            buf.writeBoolean(one.active());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, one.stack());
        }
    }

    public static BackpackStateS2C read(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        float fill = buf.readFloat();
        int count = buf.readVarInt();
        List<Held> held = new ArrayList<>(Math.min(count, 16));
        for (int i = 0; i < count; i++) {
            held.add(new Held(buf.readResourceLocation(), buf.readBoolean(), buf.readBoolean(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)));
        }
        return new BackpackStateS2C(entityId, fill, held);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
