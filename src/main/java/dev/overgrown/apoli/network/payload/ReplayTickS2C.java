package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ReplayTickS2C(int tick, int ahead) implements CustomPacketPayload {
    public static final Type<ReplayTickS2C> TYPE = new Type<>(Apoli.id("replay_tick"));
    public static final StreamCodec<ByteBuf, ReplayTickS2C> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ReplayTickS2C::tick,
        ByteBufCodecs.VAR_INT, ReplayTickS2C::ahead,
        ReplayTickS2C::new);

    @Override
    public Type<ReplayTickS2C> type() {
        return TYPE;
    }
}
