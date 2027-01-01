package dev.overgrown.apoli.network.payload;

import dev.overgrown.apoli.Apoli;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record ReplaySnapshotS2C(UUID player, boolean complete) implements CustomPacketPayload {
    public static final Type<ReplaySnapshotS2C> TYPE = new Type<>(Apoli.id("replay_snapshot"));
    public static final StreamCodec<ByteBuf, ReplaySnapshotS2C> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, ReplaySnapshotS2C::player,
        ByteBufCodecs.BOOL, ReplaySnapshotS2C::complete,
        ReplaySnapshotS2C::new);

    @Override
    public Type<ReplaySnapshotS2C> type() {
        return TYPE;
    }
}
