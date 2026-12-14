package dev.overgrown.apoli.condition.builtin.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.FluidCondition;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.FluidCtx;
import dev.overgrown.apoli.shared.EmptyCfg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;

public final class StandingOnBlockCondition implements ConditionType<BlockCtx, EmptyCfg> {

    @Override
    public MapCodec<EmptyCfg> codec() {
        return MapCodec.unit(EmptyCfg::new);
    }

    @Override
    public boolean test(EmptyCfg emptyCfg, BlockCtx blockCtx) {
        Entity actor = blockCtx.actor();
        BlockPos targetPos = blockCtx.pos();

        if (!(actor instanceof Player player) || !player.onGround()) {
            return false;
        }

        BlockPos posBelow = player.getOnPos();

        return posBelow.equals(targetPos);
    }
}