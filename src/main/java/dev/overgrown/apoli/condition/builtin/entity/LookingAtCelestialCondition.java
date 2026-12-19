package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.CelestialBody;
import dev.overgrown.apoli.util.BlockClips;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class LookingAtCelestialCondition implements ConditionType<EntityCtx, LookingAtCelestialCondition.Cfg> {
    private static final double MAX_RANGE = 256.0;
    private static final float DEFAULT_CONE_ANGLE = 6.0F;
    private static final MapCodec<Cfg> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.floatRange(0.0F, 180.0F).optionalFieldOf("cone_angle").forGetter(cfg -> Optional.of(cfg.coneAngle())),
        Codec.DOUBLE.optionalFieldOf("threshold").forGetter(cfg -> Optional.<Double>empty())
    ).apply(i, (coneAngle, threshold) -> coneAngle.isPresent() || threshold.isEmpty()
        ? new Cfg(coneAngle.orElse(DEFAULT_CONE_ANGLE))
        : new Cfg((float) Math.toDegrees(Math.acos(Mth.clamp(threshold.get(), -1.0, 1.0))), threshold.get())));

    public record Cfg(float coneAngle, double minDot) {
        public Cfg(float coneAngle) {
            this(coneAngle, Math.cos(Math.toRadians(coneAngle)));
        }
    }

    private final CelestialBody body;

    public LookingAtCelestialCondition(CelestialBody body) {
        this.body = body;
    }

    @Override
    public MapCodec<Cfg> codec() {
        return CODEC;
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx ctx) {
        Level level = ctx.level();
        if (!level.dimensionType().hasSkyLight()) return false;
        float dx = body.directionX(level);
        float dy = body.directionY(level);
        if (dy <= 0.0F) return false;
        Entity entity = ctx.raw();
        float pitch = entity.getXRot() * Mth.DEG_TO_RAD;
        float yaw = entity.getYRot() * Mth.DEG_TO_RAD;
        double dot = -Mth.sin(yaw) * Mth.cos(pitch) * dx - Mth.sin(pitch) * dy;
        if (dot < cfg.minDot) return false;
        Vec3 eye = entity.getEyePosition();
        double range = Math.min(MAX_RANGE, (level.getMaxBuildHeight() - eye.y) / dy);
        if (range <= 0.0) return true;
        Vec3 end = new Vec3(eye.x + dx * range, eye.y + dy * range, eye.z);
        ClipContext clip = new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity);
        return BlockClips.clipBypassingSelectionLock(level, clip).getType() == HitResult.Type.MISS;
    }
}
