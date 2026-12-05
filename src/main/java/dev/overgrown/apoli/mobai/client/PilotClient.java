package dev.overgrown.apoli.mobai.client;

import dev.overgrown.apoli.mixin.keybinding.KeyMappingClickCountAccessor;
import dev.overgrown.apoli.mobai.PilotNetwork;
import dev.overgrown.apoli.mobai.PlayerAi;
import dev.overgrown.apoli.mobai.RouteBlocks;
import dev.overgrown.apoli.mobai.route.Steer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * apoli:mob_ai driving in the player's own game. The server sends a route to steer along, or the keys to hold when
 * there is none; the player's input is swapped for one that takes its keys from those, the camera is aimed every frame,
 * and the player's own mouse and action keys are ignored meanwhile.
 */
public final class PilotClient {
    private PilotClient() {}

    private static final Steer STEER = new Steer();
    private static int route = -1;
    private static PilotNetwork.DrivePayload drive;
    private static Steer.Out out;
    private static Input saved;
    private static PilotInput input;
    private static long lastFrame;
    private static boolean turning;
    /** Camera easing: quick for moves that need an exact facing, gentler otherwise. */
    private static final double AIM_RATE = 15.0D, EXACT_RATE = 40.0D;

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> frame());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> reset());
    }

    public static void receive(CustomPacketPayload payload) {
        if (payload instanceof PilotNetwork.RoutePayload p) {
            route = p.id();
            STEER.set(p.route(), p.index());
        } else if (payload instanceof PilotNetwork.DrivePayload p) {
            if (!p.driven()) {
                reset();
                return;
            }
            boolean was = driven();
            drive = p;
            if (p.route() < 0) {
                route = -1;
                STEER.clear();
                out = null;
            }
            if (!was) letGo();
        }
    }

    /** Driven by apoli:mob_ai: the keys and camera are this class's. */
    public static boolean driven() {
        return drive != null && drive.driven();
    }

    /** Steering along a route now, rather than holding the keys sent. */
    public static boolean steering() {
        return route >= 0 && driven() && drive.route() == route;
    }

    /** The player's own mouse doesn't turn them while driven. */
    public static boolean blocksTurn(Entity entity) {
        return !turning && driven() && entity == Minecraft.getInstance().player;
    }

    /** The player's own keys for moving and using things are ignored while driven; chat, menus and the rest stay. */
    public static boolean blocks(KeyMapping key) {
        if (!driven()) return false;
        Options o = Minecraft.getInstance().options;
        if (key == o.keyUp || key == o.keyDown || key == o.keyLeft || key == o.keyRight || key == o.keyJump || key == o.keyShift
            || key == o.keySprint || key == o.keyAttack || key == o.keyUse || key == o.keyPickItem || key == o.keyDrop
            || key == o.keySwapOffhand) {
            return true;
        }
        for (KeyMapping slot : o.keyHotbarSlots) if (key == slot) return true;
        return false;
    }

    private static void reset() {
        route = -1;
        drive = null;
        out = null;
        STEER.clear();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) restore(player);
        saved = null;
    }

    /** Lets go of whatever the player was holding when the driving began. */
    private static void letGo() {
        Options o = Minecraft.getInstance().options;
        if (o == null) return;
        for (KeyMapping key : o.keyMappings) {
            if (!blocks(key)) continue;
            key.setDown(false);
            ((KeyMappingClickCountAccessor) key).apoli$setClickCount(0);
        }
    }

    private static void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (driven()) {
            if (!(player.input instanceof PilotInput)) {
                saved = player.input;
                if (input == null) input = new PilotInput();
                player.input = input;
            }
        } else {
            restore(player);
        }
    }

    private static void restore(LocalPlayer player) {
        if (player.input instanceof PilotInput) {
            player.input = saved != null ? saved : new net.minecraft.client.player.KeyboardInput(Minecraft.getInstance().options);
            saved = null;
        }
    }

    /** One tick of steering, for {@link PilotInput}. */
    static Steer.Out steer(LocalPlayer player) {
        out = STEER.tick(new View(player));
        sprint(player, out.sprint);
        return out;
    }

    /** The keys the server sent, for {@link PilotInput} when there is no route; 0 when not driven. */
    static int keys(LocalPlayer player) {
        PilotNetwork.DrivePayload d = drive;
        int keys = d == null || !d.driven() ? 0 : d.keys();
        sprint(player, (keys & PilotNetwork.KEY_SPRINT) != 0 && (keys & PilotNetwork.KEY_FORWARD) != 0);
        return keys;
    }

    private static void sprint(LocalPlayer player, boolean sprint) {
        if (sprint && player.getFoodData().getFoodLevel() > 6 && !player.isUsingItem()) player.setSprinting(true);
        else if (!sprint && player.isSprinting()) player.setSprinting(false);
    }

    private static void frame() {
        long now = System.nanoTime();
        double dt = lastFrame == 0L ? 0.0D : Math.min(0.1D, (now - lastFrame) / 1.0E9D);
        lastFrame = now;
        if (!driven()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        Steer.Out o = steering() ? out : null;
        PilotNetwork.DrivePayload d = drive;
        float yaw, pitch;
        double rate = AIM_RATE;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        if (o != null && o.look && o.exact) {
            yaw = o.yaw;
            pitch = o.pitch;
            rate = EXACT_RATE;
        } else if (d.look() != PilotNetwork.LOOK_NONE) {
            Vec3 eye = player.getEyePosition(partial);
            Vec3 at;
            if (d.look() == PilotNetwork.LOOK_ENTITY) {
                Entity e = mc.level.getEntity(d.entity());
                if (e == null) return;
                at = PlayerAi.aimPoint(e, eye, partial);
            } else {
                at = new Vec3(d.x(), d.y(), d.z());
            }
            double dx = at.x - eye.x, dy = at.y - eye.y, dz = at.z - eye.z;
            yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        } else if (o != null && o.look) {
            yaw = o.yaw;
            pitch = o.pitch;
        } else if (!steering()) {
            // Holding keys: face where the server turned the player.
            yaw = d.yaw();
            pitch = d.pitch();
        } else {
            return;
        }
        double k = 1.0D - Math.exp(-dt * rate);
        double ty = Mth.wrapDegrees(yaw - player.getYRot()) * k;
        double tp = (Mth.clamp(pitch, -90.0F, 90.0F) - player.getXRot()) * k;
        if (ty != 0.0D || tp != 0.0D) {
            turning = true;
            try {
                player.turn(ty / 0.15D, tp / 0.15D);
            } finally {
                turning = false;
            }
        }
    }

    private record View(LocalPlayer player) implements Steer.View {
        @Override public double x() { return player.getX(); }
        @Override public double y() { return player.getY(); }
        @Override public double z() { return player.getZ(); }
        @Override public boolean onGround() { return player.onGround(); }
        @Override public boolean inWater() { return player.isInWater(); }
        @Override public boolean onClimbable() { return player.onClimbable(); }
        @Override public float yaw() { return player.getYRot(); }
        @Override public boolean open(int x, int y, int z) { return RouteBlocks.open(player.level(), new BlockPos(x, y, z)); }
        @Override public boolean solid(int x, int y, int z) { return RouteBlocks.solid(player.level(), new BlockPos(x, y, z)); }
    }
}
