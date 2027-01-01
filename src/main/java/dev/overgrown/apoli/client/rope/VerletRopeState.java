package dev.overgrown.apoli.client.rope;

import dev.overgrown.apoli.rope.RopeAnchor;
import dev.overgrown.apoli.rope.RopeLook;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.overgrown.apoli.rope.RopeConstants.GOAL_ROPE_SEGMENT_LENGTH;

public class VerletRopeState {

    public final int id;
    public final RopeAnchor from;
    public final RopeAnchor to;
    public final @Nullable UUID owner;
    public final boolean controllable;
    public double length;
    public double targetLength;
    public float maxLength;
    public List<RopePoint> points;
    public double segmentLength;
    public final RopeLook look;
    public boolean visible;

    public VerletRopeState(int id, RopeAnchor from, RopeAnchor to, double length, float maxLength,
                           RopeLook look, @Nullable UUID owner, boolean controllable, Level level) {
        this.id = id;
        this.from = from;
        this.to = to;
        this.owner = owner;
        this.controllable = controllable;
        this.maxLength = maxLength;
        this.look = look;

        Vec3 a = from.position(level);
        Vec3 b = to.position(level);
        this.visible = a != null && b != null;
        if (visible) length = look.drawnLength(a.distanceTo(b), length);
        this.length = length;
        this.targetLength = length;

        if (a == null) a = (b != null ? b.add(0, length, 0) : Vec3.ZERO);
        if (b == null) b = a.subtract(0, length, 0);
        lay(a, b);
    }

    public void lay(Vec3 a, Vec3 b) {
        int segments = Math.max(2, (int) Math.round(length / GOAL_ROPE_SEGMENT_LENGTH));
        this.segmentLength = length / segments;
        this.points = new ArrayList<>(segments + 1);
        Vec3 jitter = new Vec3((Math.random() - 0.5) * 1e-4, 0, (Math.random() - 0.5) * 1e-4);
        for (int i = 0; i <= segments; i++) {
            points.add(new RopePoint(a.lerp(b, i / (double) segments).add(jitter)));
        }
    }

    public void tighten(Vec3 a, Vec3 b) {
        double reach = Math.sqrt(Math.max(0, length * length - a.distanceToSqr(b)));
        int last = points.size() - 1;
        for (int i = 1; i < last; i++) {
            RopePoint p = points.get(i);
            double along = i / (double) last;
            double limit = 2 * reach * along * (1 - along);
            Vec3 straight = a.lerp(b, along);
            Vec3 hanging = p.pos.subtract(straight);
            if (hanging.lengthSqr() <= limit * limit) continue;
            p.pos = straight.add(hanging.normalize().scale(limit));
        }
    }

    public @Nullable Vec3 anchorAwayFrom(int localEntityId, Level level) {
        if (from instanceof RopeAnchor.OfEntity e && e.networkId() == localEntityId) return to.position(level);
        return from.position(level);
    }

    public boolean drivenBy(UUID localUuid) {
        return controllable && localUuid.equals(owner);
    }
}
