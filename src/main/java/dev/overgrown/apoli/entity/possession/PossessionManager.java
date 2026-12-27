package dev.overgrown.apoli.entity.possession;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.network.payload.PossessionSyncS2C;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PossessionManager {

    private record Session(ServerPlayer possessor, LivingEntity host, long endTick, @Nullable BiEntityAction endAction,
                           boolean hostAttacks, @Nullable PowerCause.Frame cause) {}

    private static final Map<UUID, Session> BY_POSSESSOR = new HashMap<>();
    private static final List<Session> ENDING = new ArrayList<>();

    private PossessionManager() {}

    public static boolean canPossess(ServerPlayer possessor, Entity target) {
        if (!(target instanceof LivingEntity host) || host == possessor) return false;
        if (host instanceof Player watched) {
            if (!(watched instanceof ServerPlayer) || watched.isSpectator()) return false;
            if (Possession.hostOf(watched) != null || Possession.possessorOf(possessor) != null) return false;
        } else if (!(host instanceof Mob) || host instanceof EnderDragon) {
            return false;
        }
        if (possessor.isRemoved() || !possessor.isAlive() || possessor.isSpectator()) return false;
        if (host.isRemoved() || !host.isAlive()) return false;
        if (host.level() != possessor.level()) return false;
        Entity current = Possession.possessorOf(host);
        return current == null || current == possessor;
    }

    public static boolean start(ServerPlayer possessor, LivingEntity host, int duration, @Nullable BiEntityAction endAction,
                                boolean hostAttacks) {
        if (!canPossess(possessor, host)) return false;
        long endTick = duration > 0 ? possessor.server.overworld().getGameTime() + duration : -1L;
        Session existing = BY_POSSESSOR.get(possessor.getUUID());
        if (existing != null) {
            if (existing.host() == host) {
                BY_POSSESSOR.put(possessor.getUUID(), new Session(possessor, host, endTick, endAction, hostAttacks, PowerCause.current()));
                return true;
            }
            finish(existing);
            if (!canPossess(possessor, host)) return false;
        }
        possessor.stopRiding();
        if (host instanceof Mob mob) {
            mob.stopRiding();
            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.setXxa(0.0f);
            mob.setYya(0.0f);
            mob.setZza(0.0f);
            mob.setJumping(false);
        }
        BY_POSSESSOR.put(possessor.getUUID(), new Session(possessor, host, endTick, endAction, hostAttacks, PowerCause.current()));
        Possession.link(possessor, host);
        if (host instanceof Player) {
            possessor.setCamera(host);
        } else {
            possessor.connection.teleport(host.getX(), host.getY(), host.getZ(), host.getYRot(), host.getXRot());
        }
        possessor.resetFallDistance();
        possessor.refreshDimensions();
        ApoliNetwork.broadcastPossession(possessor, host, new PossessionSyncS2C(possessor.getId(), host.getId()));
        return true;
    }

    public static void end(Entity entity) {
        Session session = sessionOf(entity);
        if (session != null) finish(session);
    }

    public static boolean hostAttacks(Player possessor) {
        Session session = BY_POSSESSOR.get(possessor.getUUID());
        return session != null && session.hostAttacks() && session.host() instanceof Mob
            && session.host().getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE);
    }

    public static void tick(MinecraftServer server) {
        if (BY_POSSESSOR.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Session session : BY_POSSESSOR.values()) {
            ServerPlayer possessor = session.possessor();
            LivingEntity host = session.host();
            if (possessor.isRemoved() || !possessor.isAlive() || possessor.isSpectator()
                || host.isRemoved() || !host.isAlive() || possessor.level() != host.level()
                || Possession.hostOf(possessor) != host
                || (host instanceof Player && possessor.getCamera() != host)
                || (session.endTick() >= 0 && now >= session.endTick())) {
                ENDING.add(session);
            }
        }
        if (ENDING.isEmpty()) return;
        for (Session session : ENDING) finish(session);
        ENDING.clear();
    }

    public static void syncTo(ServerPlayer viewer, Entity tracked) {
        Entity host = Possession.hostOf(tracked);
        if (host != null) {
            ApoliNetwork.sendPossession(viewer, new PossessionSyncS2C(tracked.getId(), host.getId()));
        }
        Entity possessor = Possession.possessorOf(tracked);
        if (possessor != null) {
            ApoliNetwork.sendPossession(viewer, new PossessionSyncS2C(possessor.getId(), tracked.getId()));
        }
    }

    public static void clearAll() {
        for (Session session : BY_POSSESSOR.values()) Possession.unlink(session.possessor());
        BY_POSSESSOR.clear();
        ENDING.clear();
    }

    @Nullable
    private static Session sessionOf(Entity entity) {
        Session session = BY_POSSESSOR.get(entity.getUUID());
        if (session != null) return session;
        Entity possessor = Possession.possessorOf(entity);
        return possessor == null ? null : BY_POSSESSOR.get(possessor.getUUID());
    }

    private static void finish(Session session) {
        if (BY_POSSESSOR.remove(session.possessor().getUUID()) != session) return;
        ServerPlayer possessor = session.possessor();
        LivingEntity host = session.host();
        Possession.unlink(possessor);
        if (host instanceof Player) {
            if (!possessor.isRemoved() && possessor.getCamera() == host) possessor.setCamera(possessor);
        } else {
            host.resetFallDistance();
            host.setDeltaMovement(Vec3.ZERO);
            host.setShiftKeyDown(false);
            host.setSprinting(false);
        }
        possessor.refreshDimensions();
        ApoliNetwork.broadcastPossession(possessor, host, new PossessionSyncS2C(possessor.getId(), -1));
        if (session.endAction() != null && !(possessor.isRemoved() && host.isRemoved())) {
            PowerCause.run(session.cause(), () -> session.endAction().run(new BiEntityCtx(possessor, host, possessor.level())));
        }
    }
}
