package dev.overgrown.apoli.mobai;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import dev.overgrown.apoli.entity.possession.Possession;
import dev.overgrown.apoli.mobai.route.Steer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * apoli:mob_ai on a player. The goals run on a {@link PlayerPilot} standing where the player is; while any such power is
 * active, the player's movement, look, jumping, attacking and items are taken over: their game steers along the route
 * sent from here, or holds the keys sent from here, so the server sees ordinary movement. Chat and commands stay theirs.
 * Possession takes precedence while it lasts.
 */
public final class PlayerAi {
    private PlayerAi() {}

    /** Degrees the head turns per tick, sideways and up or down. */
    private static final float TURN = 30.0F, TILT = 20.0F;
    /** How far from straight a direction may be and still press its key (about 67 degrees). */
    private static final double KEY = 0.38D;
    /** A goal's speed at or above this sprints. */
    private static final double SPRINT = 1.15D;

    private static final class Driver {
        PlayerPilot pilot;
        float yaw, pitch;
        boolean sent;
        long synced = Long.MIN_VALUE;
        EntityDimensions size;
        /** The route the player's game is steering along. */
        int route = -1;
        /** The last drive sent; the game keeps to it until a new one comes. */
        PilotNetwork.DrivePayload drive;
        final Steer steer = new Steer();
    }

    /** Steer on the server and send keys even to games that could steer themselves (GameTests). */
    public static boolean serverSteer;

    private static final Map<UUID, Driver> DRIVERS = new HashMap<>();
    private static boolean listening;

    static void listen() {
        if (listening) return;
        listening = true;
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            DRIVERS.remove(handler.player.getUUID());
            PlayerWork.forget(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            DRIVERS.clear();
            PlayerWork.clear();
        });
    }

    /** The player's stand-in, made for this player and level, and placed where they are this tick. */
    static PlayerPilot pilot(ServerPlayer player) {
        Driver d = DRIVERS.computeIfAbsent(player.getUUID(), u -> new Driver());
        if (d.pilot == null || d.pilot.player != player || d.pilot.level() != player.level()) {
            d.pilot = new PlayerPilot(PlayerPilot.TYPE, player.level());
            d.pilot.player = player;
            d.size = null;
            d.yaw = player.getYRot();
            d.pitch = player.getXRot();
            d.sent = false;
            d.synced = Long.MIN_VALUE;
        }
        long now = player.level().getGameTime();
        if (d.synced != now) {
            d.synced = now;
            sync(d.pilot, player, d);
        }
        return d.pilot;
    }

    /** The stand-in a player already has, if any. */
    static PlayerPilot existing(ServerPlayer player) {
        Driver d = DRIVERS.get(player.getUUID());
        return d == null || d.pilot == null || d.pilot.player != player ? null : d.pilot;
    }

    private static void sync(PlayerPilot p, ServerPlayer player, Driver d) {
        p.tickCount++;
        p.setPos(player.getX(), player.getY(), player.getZ());
        p.setYRot(d.yaw);
        p.setYHeadRot(d.yaw);
        p.yBodyRot = d.yaw;
        p.setXRot(d.pitch);
        p.setOnGround(player.onGround());
        p.setDeltaMovement(player.getDeltaMovement());
        EntityDimensions size = player.getDimensions(player.getPose());
        if (!size.equals(d.size)) {
            d.size = size;
            p.refreshDimensions();
        }
        p.getSensing().tick();
    }

    /** After every power has ticked: steer each driven player, and let go of those whose powers stopped. */
    static void endTick() {
        if (DRIVERS.isEmpty()) return;
        for (Map.Entry<UUID, Driver> e : new ArrayList<>(DRIVERS.entrySet())) {
            Driver d = e.getValue();
            PlayerPilot p = d.pilot;
            ServerPlayer player = p == null ? null : p.player;
            if (player == null || player.isRemoved()) {
                // Died or left: give the keys back to whoever is still connected.
                if (player != null) release(player, d);
                DRIVERS.remove(e.getKey());
                continue;
            }
            try {
                MobAiPower.tickStored(p);
            } catch (RuntimeException ignored) {
            }
            if (MobAiPower.state(p).applied.isEmpty()) {
                release(player, d);
                DRIVERS.remove(e.getKey());
                continue;
            }
            try {
                drive(player, p, d);
            } catch (RuntimeException ignored) {
            }
        }
    }

    /** Possessing something, or possessed: possession has the player's input. */
    static boolean possessed(ServerPlayer player) {
        return Possession.possessorOf(player) != null || Possession.hostOf(player) != null;
    }

    private static void release(ServerPlayer player, Driver d) {
        if (d.sent) send(player, PilotNetwork.DrivePayload.NONE);
        d.sent = false;
        d.route = -1;
        d.drive = null;
        PlayerWork.endTick(player);
    }

    private static void drive(ServerPlayer player, PlayerPilot p, Driver d) {
        if (possessed(player)) {
            // Possession has the input now; take it back once it ends.
            if (d.sent) release(player, d);
            return;
        }
        if (!d.sent) {
            d.sent = true;
            d.route = -1;
            d.drive = null;
            d.yaw = player.getYRot();
            d.pitch = player.getXRot();
        }
        PathNavigation nav = p.getNavigation();
        nav.tick();
        PlayerNavigation.RoutePath route = nav instanceof PlayerNavigation pn ? pn.route() : null;
        if (route != null) {
            MobPathingPower.Config cfg = MobPathingPower.config(p);
            PlayerWork.forRoute(player, route, cfg == null ? MobPathingPower.DEFAULT_THROWAWAY : cfg.throwaway());
            route = ((PlayerNavigation) nav).route();
        }
        PlayerWork.endTick(player);
        MoveControl move = p.getMoveControl();
        boolean moving = move.hasWanted();
        double wx = move.getWantedX(), wz = move.getWantedZ(), speed = move.getSpeedModifier();
        move.tick();
        p.getJumpControl().tick();
        boolean jump = p.jumpingNow();
        LookControl look = p.getLookControl();
        boolean looking = look.isLookingAtTarget();
        double lx = look.getWantedX(), ly = look.getWantedY(), lz = look.getWantedZ();
        look.tick();
        LivingEntity aim = looking ? lookTarget(p, lx, ly, lz) : null;
        if (aim != null) {
            // A player aims at the body, not the eyes: up close the eyes are above their own.
            Vec3 at = aimPoint(aim, player.getEyePosition(), 1.0F);
            lx = at.x;
            ly = at.y;
            lz = at.z;
        }

        boolean clientSteers = !serverSteer && player.connection != null && ServerPlayNetworking.canSend(player, PilotNetwork.RoutePayload.CHANNEL);
        if (clientSteers) {
            if (route != null) {
                if (route.id != d.route) {
                    d.route = route.id;
                    send(player, new PilotNetwork.RoutePayload(route.id, route.index(), route.route));
                }
                PilotNetwork.DrivePayload drive = lookPayload(route.id, looking, aim, lx, ly, lz);
                if (!drive.equals(d.drive)) {
                    d.drive = drive;
                    send(player, drive);
                }
                // The game steers and aims now; keep its facing here for when keys take over again.
                d.yaw = player.getYRot();
                d.pitch = player.getXRot();
                return;
            }
            // The route ran out: the keys sent below take over from it.
            d.route = -1;
        }

        if (route != null) {
            steerHere(player, d, route, looking, lx, ly, lz);
            return;
        }

        double dx = wx - player.getX(), dz = wz - player.getZ();
        if (dx * dx + dz * dz < 0.0025D) moving = false;
        float moveYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float wantYaw = d.yaw, wantPitch = d.pitch;
        if (looking) {
            Vec3 eye = player.getEyePosition();
            double ex = lx - eye.x, ey = ly - eye.y, ez = lz - eye.z;
            wantYaw = (float) (Mth.atan2(ez, ex) * Mth.RAD_TO_DEG) - 90.0F;
            wantPitch = (float) -(Mth.atan2(ey, Math.sqrt(ex * ex + ez * ez)) * Mth.RAD_TO_DEG);
        } else if (moving && dx * dx + dz * dz > 0.36D) {
            // Only face where it walks when that point isn't right underfoot: up close the direction swings wildly.
            wantYaw = moveYaw;
            wantPitch = 0.0F;
        }
        d.yaw = Mth.approachDegrees(d.yaw, wantYaw, TURN);
        d.pitch = Mth.clamp(Mth.approach(d.pitch, Mth.clamp(wantPitch, -90.0F, 90.0F), TILT), -90.0F, 90.0F);

        int flags = 0;
        if (moving) {
            double off = Mth.wrapDegrees(moveYaw - d.yaw) * Mth.DEG_TO_RAD;
            double forward = Math.cos(off), left = -Math.sin(off);
            if (forward > KEY) flags |= PilotNetwork.KEY_FORWARD;
            if (forward < -KEY) flags |= PilotNetwork.KEY_BACK;
            if (left > KEY) flags |= PilotNetwork.KEY_LEFT;
            if (left < -KEY) flags |= PilotNetwork.KEY_RIGHT;
            if (speed >= SPRINT && forward > KEY) flags |= PilotNetwork.KEY_SPRINT;
        }
        // Keep afloat, as a mob's float goal does.
        if (jump || player.isInLava() || (player.isInWater() && player.getFluidHeight(FluidTags.WATER) > player.getFluidJumpThreshold())) {
            flags |= PilotNetwork.KEY_JUMP;
        }
        keys(player, d, flags);
    }

    /** Sends the keys to hold and the way to face, when they change. */
    private static void keys(ServerPlayer player, Driver d, int flags) {
        PilotNetwork.DrivePayload drive = new PilotNetwork.DrivePayload(-1, flags, d.yaw, d.pitch, PilotNetwork.LOOK_NONE, -1, 0, 0, 0);
        if (!drive.equals(d.drive)) {
            d.drive = drive;
            send(player, drive);
        }
    }

    /** The goals' target, when that is what they look at (a mob looks at its target's eyes). */
    private static LivingEntity lookTarget(PlayerPilot p, double lx, double ly, double lz) {
        LivingEntity target = p.getTarget();
        return target != null && target.getEyePosition().distanceToSqr(lx, ly, lz) < 1.0D ? target : null;
    }

    /** Where a player aims at an entity: its body, at eye height when that is within the middle of it. */
    public static Vec3 aimPoint(Entity e, Vec3 eye, float partial) {
        Vec3 pos = e.getPosition(partial);
        double h = e.getBbHeight();
        return new Vec3(pos.x, Mth.clamp(eye.y, pos.y + h * 0.3D, pos.y + h * 0.7D), pos.z);
    }

    /** What the goals want looked at: their target when that is what they look at, else the point. */
    private static PilotNetwork.DrivePayload lookPayload(int route, boolean looking, LivingEntity aim, double lx, double ly, double lz) {
        if (!looking) return new PilotNetwork.DrivePayload(route, 0, 0.0F, 0.0F, PilotNetwork.LOOK_NONE, -1, 0, 0, 0);
        if (aim != null) return new PilotNetwork.DrivePayload(route, 0, 0.0F, 0.0F, PilotNetwork.LOOK_ENTITY, aim.getId(), 0, 0, 0);
        // Rounded, so a still point doesn't resend.
        return new PilotNetwork.DrivePayload(route, 0, 0.0F, 0.0F, PilotNetwork.LOOK_POINT, -1, Math.round(lx * 8) / 8.0D, Math.round(ly * 8) / 8.0D, Math.round(lz * 8) / 8.0D);
    }

    /** Steers along the route here and sends the keys, for games that can't steer themselves. */
    private static void steerHere(ServerPlayer player, Driver d, PlayerNavigation.RoutePath route, boolean looking, double lx, double ly, double lz) {
        Steer steer = d.steer;
        steer.set(route.route, route.index());
        Steer.Out out = steer.tick(new ServerView(player, d.yaw));
        float wantYaw = d.yaw, wantPitch = d.pitch, rate = TURN;
        if (out.look && out.exact) {
            wantYaw = out.yaw;
            wantPitch = out.pitch;
            rate = 60.0F;
        } else if (looking) {
            Vec3 eye = player.getEyePosition();
            double ex = lx - eye.x, ey = ly - eye.y, ez = lz - eye.z;
            wantYaw = (float) (Mth.atan2(ez, ex) * Mth.RAD_TO_DEG) - 90.0F;
            wantPitch = (float) -(Mth.atan2(ey, Math.sqrt(ex * ex + ez * ez)) * Mth.RAD_TO_DEG);
        } else if (out.look) {
            wantYaw = out.yaw;
            wantPitch = out.pitch;
        }
        d.yaw = Mth.approachDegrees(d.yaw, wantYaw, rate);
        d.pitch = Mth.clamp(Mth.approach(d.pitch, Mth.clamp(wantPitch, -90.0F, 90.0F), rate), -90.0F, 90.0F);
        // Keys for the way the camera faces now.
        steer.set(route.route, route.index());
        out = steer.tick(new ServerView(player, d.yaw));
        int flags = 0;
        if (out.forward > 0) flags |= PilotNetwork.KEY_FORWARD;
        if (out.forward < 0) flags |= PilotNetwork.KEY_BACK;
        if (out.left > 0) flags |= PilotNetwork.KEY_LEFT;
        if (out.left < 0) flags |= PilotNetwork.KEY_RIGHT;
        if (out.jump) flags |= PilotNetwork.KEY_JUMP;
        if (out.sneak) flags |= PilotNetwork.KEY_SNEAK;
        if (out.sprint) flags |= PilotNetwork.KEY_SPRINT;
        keys(player, d, flags);
    }

    /** The route steering's view of a player on the server. */
    record ServerView(ServerPlayer player, float yaw) implements Steer.View {
        @Override public double x() { return player.getX(); }
        @Override public double y() { return player.getY(); }
        @Override public double z() { return player.getZ(); }
        @Override public boolean onGround() { return player.onGround(); }
        @Override public boolean inWater() { return player.isInWater(); }
        @Override public boolean onClimbable() { return player.onClimbable(); }
        @Override public boolean open(int x, int y, int z) { return RouteBlocks.open(player.level(), new BlockPos(x, y, z)); }
        @Override public boolean solid(int x, int y, int z) { return RouteBlocks.solid(player.level(), new BlockPos(x, y, z)); }
    }

    private static void send(ServerPlayer player, PilotNetwork.Payload payload) {
        if (player.connection == null || !ServerPlayNetworking.canSend(player, payload.channel())) return;
        net.minecraft.network.FriendlyByteBuf buf = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
        payload.write(buf);
        ServerPlayNetworking.send(player, payload.channel(), buf);
    }
}
