package dev.overgrown.apoli.condition.builtin.entity;


import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class LookingAtSunCondition implements ConditionType<EntityCtx, LookingAtSunCondition.Cfg> {
    public record Cfg(double threshold) {}


    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.DOUBLE.optionalFieldOf("threshold", 0.995).forGetter(Cfg::threshold)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, EntityCtx entityCtx) {
        Entity player = entityCtx.entity();
        Level level = player.level();

        if (level.isNight() || level.dimensionType().hasFixedTime()) {
            return false;
        }

        BlockPos eyeBlockPos = BlockPos.containing(player.getEyePosition(1.0F));
        if (!level.canSeeSky(eyeBlockPos)) {
            return false;
        }

        float sunAngle = level.getTimeOfDay(1.0F) * Mth.TWO_PI;

        Vec3 sunDir = new Vec3(
                -Math.sin(sunAngle),
                Math.cos(sunAngle),
                0.0
        ).normalize();

        Vec3 lookVec = player.getLookAngle().normalize();

        if (lookVec.dot(sunDir) < cfg.threshold) {
            return false;
        }

        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 endPos = eyePos.add(sunDir.scale(248.0F));

        BlockHitResult hitResult = level.clip(new ClipContext(
                eyePos,
                endPos,
                ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE,
                player
        ));

        return hitResult.getType() == HitResult.Type.MISS;
    }
}