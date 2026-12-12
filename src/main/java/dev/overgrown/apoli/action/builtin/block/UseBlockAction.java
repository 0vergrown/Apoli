package dev.overgrown.apoli.action.builtin.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.UseSimulation;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.BlockCtx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class UseBlockAction implements ActionType<BlockCtx, UseBlockAction.Cfg> {
    public record Cfg(UseSimulation.Cfg use, Optional<Direction> direction) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            UseSimulation.CFG_CODEC.forGetter(Cfg::use),
            LoggedOptionalField.strict("direction", Direction.CODEC).forGetter(Cfg::direction)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, BlockCtx ctx) {
        if (!(ctx.level() instanceof ServerLevel level)) return;
        BlockPos pos = ctx.pos();
        Vec3 center = Vec3.atCenterOf(pos);
        Direction face = cfg.direction().orElseGet(() -> facing(ctx, center));
        Vec3 hit = cfg.direction().isEmpty() && ctx.hit() != null ? ctx.hit()
            : center.add(face.getStepX() * 0.5D, face.getStepY() * 0.5D, face.getStepZ() * 0.5D);
        UseSimulation.onBlock(ctx.actor(), level, new BlockHitResult(hit, face, pos, false), cfg.use());
    }

    private static Direction facing(BlockCtx ctx, Vec3 center) {
        Vec3 from = ctx.hit() != null ? ctx.hit() : ctx.actor() != null ? ctx.actor().getEyePosition() : null;
        if (from == null) return Direction.UP;
        return Direction.getNearest(from.x - center.x, from.y - center.y, from.z - center.z);
    }
}
