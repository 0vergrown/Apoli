package dev.overgrown.apoli.condition.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Comparison;
import dev.overgrown.apoli.shared.EmptyCfg;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public class LookingAtMoonCondition implements ConditionType<EntityCtx, LookingAtMoonCondition.Cfg> {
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

        if (!level.isNight() || level.dimensionType().hasFixedTime()) {
            return false;
        }

        BlockPos eyeBlockPos = BlockPos.containing(player.getEyePosition(1.0F));
        if (!level.canSeeSky(eyeBlockPos)) {
            return false;
        }

        float celestialAngle = level.getTimeOfDay(1.0F) * Mth.TWO_PI;
        double moonAngle = celestialAngle + Math.PI;

        Vec3 moonDir = new Vec3(
                -Math.sin(moonAngle),
                Math.cos(moonAngle),
                0.0
        ).normalize();

        Vec3 lookVec = player.getLookAngle().normalize();

        if (lookVec.dot(moonDir) < cfg.threshold) {
            return false;
        }

        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 endPos = eyePos.add(moonDir.scale(248.0F));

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