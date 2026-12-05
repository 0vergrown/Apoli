package dev.overgrown.apoli.mobai;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.mobai.route.Route;
import dev.overgrown.apoli.mobai.route.Step;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/** What the server tells a driven player's game: the route to steer along, and what to look at. */
public final class PilotNetwork {
    private PilotNetwork() {}

    private static final int MAX_STEPS = 4096;

    public static final int LOOK_NONE = 0, LOOK_ENTITY = 1, LOOK_POINT = 2;
    /** Keys a driven player's game holds down while it has no route to steer along. */
    public static final int KEY_FORWARD = 1, KEY_BACK = 2, KEY_LEFT = 4, KEY_RIGHT = 8, KEY_JUMP = 16, KEY_SNEAK = 32, KEY_SPRINT = 64;

    /** Server → driven player: a new route. */
    public record RoutePayload(int id, int index, Route route) implements CustomPacketPayload {
        public static final Type<RoutePayload> TYPE = new Type<>(Apoli.id("pilot_route"));
        public static final StreamCodec<FriendlyByteBuf, RoutePayload> CODEC = StreamCodec.of(RoutePayload::write, RoutePayload::read);

        private static void write(FriendlyByteBuf buf, RoutePayload p) {
            Route r = p.route;
            buf.writeVarInt(p.id);
            buf.writeVarInt(p.index);
            buf.writeVarInt(r.sx);
            buf.writeVarInt(r.sy);
            buf.writeVarInt(r.sz);
            buf.writeBoolean(r.reached);
            int n = Math.min(MAX_STEPS, r.size());
            buf.writeVarInt(n);
            for (int i = 0; i < n; i++) {
                Step s = r.steps.get(i);
                buf.writeByte(s.kind);
                buf.writeVarInt(s.x);
                buf.writeVarInt(s.y);
                buf.writeVarInt(s.z);
                buf.writeVarInt(s.breaks.length);
                for (long b : s.breaks) buf.writeLong(b);
                buf.writeLong(s.place);
                buf.writeLong(s.against);
                buf.writeBoolean(s.sprint);
            }
        }

        private static RoutePayload read(FriendlyByteBuf buf) {
            int id = buf.readVarInt(), index = buf.readVarInt();
            int sx = buf.readVarInt(), sy = buf.readVarInt(), sz = buf.readVarInt();
            boolean reached = buf.readBoolean();
            int n = Math.min(MAX_STEPS, buf.readVarInt());
            List<Step> steps = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                int kind = buf.readByte();
                int x = buf.readVarInt(), y = buf.readVarInt(), z = buf.readVarInt();
                int nb = Math.min(8, buf.readVarInt());
                long[] breaks = new long[nb];
                for (int j = 0; j < nb; j++) breaks[j] = buf.readLong();
                long place = buf.readLong(), against = buf.readLong();
                boolean sprint = buf.readBoolean();
                steps.add(new Step(kind, x, y, z, breaks, place, against, sprint));
            }
            return new RoutePayload(id, index, new Route(sx, sy, sz, steps, reached));
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Server → driven player, when it changes: which route is current, and what the goals want looked at. With no route
     * (-1) the game holds {@code keys} and turns toward {@code yaw} and {@code pitch} instead. {@code keys} of -1 lets the
     * player go.
     */
    public record DrivePayload(int route, int keys, float yaw, float pitch, int look, int entity, double x, double y, double z)
        implements CustomPacketPayload {
        public static final Type<DrivePayload> TYPE = new Type<>(Apoli.id("pilot_drive"));
        public static final StreamCodec<FriendlyByteBuf, DrivePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.route);
                buf.writeVarInt(p.keys);
                buf.writeFloat(p.yaw);
                buf.writeFloat(p.pitch);
                buf.writeByte(p.look);
                buf.writeVarInt(p.entity);
                buf.writeDouble(p.x);
                buf.writeDouble(p.y);
                buf.writeDouble(p.z);
            },
            buf -> new DrivePayload(buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble()));

        public static final DrivePayload NONE = new DrivePayload(-1, -1, 0.0F, 0.0F, LOOK_NONE, -1, 0, 0, 0);

        public boolean driven() {
            return keys >= 0;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
