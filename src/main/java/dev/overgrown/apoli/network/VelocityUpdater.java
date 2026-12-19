package dev.overgrown.apoli.network;

import dev.overgrown.apoli.ApoliNetwork;
import dev.overgrown.apoli.network.payload.ApplyVelocityS2C;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class VelocityUpdater {
    private static final double MOTION_PACKET_LIMIT = 3.9;
    private static final ThreadLocal<HitScope> HIT_SCOPE = ThreadLocal.withInitial(HitScope::new);

    private VelocityUpdater() {}

    public static void apply(Entity recipient, Vec3 worldDelta, boolean set) {
        HitScope scope = HIT_SCOPE.get();
        if (scope.depth > 0) {
            scope.pending.add(new Pending(recipient, worldDelta, set));
            return;
        }
        applyNow(recipient, worldDelta, set);
    }

    public static void enterHit() {
        HIT_SCOPE.get().depth++;
    }

    public static void exitHit() {
        HitScope scope = HIT_SCOPE.get();
        if (--scope.depth > 0 || scope.pending.isEmpty()) return;
        Pending[] due = scope.pending.toArray(new Pending[0]);
        scope.pending.clear();
        for (Pending pending : due) {
            if (!pending.recipient.isRemoved()) applyNow(pending.recipient, pending.delta, pending.set);
        }
    }

    private static void applyNow(Entity recipient, Vec3 worldDelta, boolean set) {
        if (recipient instanceof Player) {
            if (recipient.hurtMarked && recipient.level() instanceof ServerLevel level) {
                Vec3 combined = set ? worldDelta : recipient.getDeltaMovement().add(worldDelta);
                if (fitsMotionPacket(combined)) {
                    recipient.setDeltaMovement(combined);
                    return;
                }
                level.getChunkSource().broadcastAndSend(recipient, new ClientboundSetEntityMotionPacket(recipient));
                recipient.hurtMarked = false;
            }
        } else {
            Vec3 current = recipient.getDeltaMovement();
            recipient.setDeltaMovement(set ? worldDelta : current.add(worldDelta));
            recipient.hasImpulse = true;
        }
        ApoliNetwork.sendApplyVelocityToTrackers(recipient,
            new ApplyVelocityS2C(recipient.getId(), worldDelta.x, worldDelta.y, worldDelta.z, set));
    }

    private static boolean fitsMotionPacket(Vec3 velocity) {
        return Math.abs(velocity.x) <= MOTION_PACKET_LIMIT
            && Math.abs(velocity.y) <= MOTION_PACKET_LIMIT
            && Math.abs(velocity.z) <= MOTION_PACKET_LIMIT;
    }

    private record Pending(Entity recipient, Vec3 delta, boolean set) {}

    private static final class HitScope {
        private int depth;
        private final List<Pending> pending = new ArrayList<>();
    }
}
