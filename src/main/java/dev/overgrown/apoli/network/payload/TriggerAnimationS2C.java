package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public record TriggerAnimationS2C(int entityId, @Nullable String trigger, @Nullable String controller,
                                  @Nullable ResourceLocation power, boolean stop) {
    public static final ResourceLocation CHANNEL = Apoli.id("trigger_animation");

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeNullable(trigger, FriendlyByteBuf::writeUtf);
        buf.writeNullable(controller, FriendlyByteBuf::writeUtf);
        buf.writeNullable(power, FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(stop);
    }

    public static TriggerAnimationS2C read(FriendlyByteBuf buf) {
        return new TriggerAnimationS2C(
            buf.readVarInt(),
            buf.readNullable(FriendlyByteBuf::readUtf),
            buf.readNullable(FriendlyByteBuf::readUtf),
            buf.readNullable(FriendlyByteBuf::readResourceLocation),
            buf.readBoolean());
    }
}
