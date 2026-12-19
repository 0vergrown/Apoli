package dev.overgrown.apoli.condition.builtin.block;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.builtin.entity.OnBlockCondition;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.shared.EmptyCfg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

public final class StandingOnBlockCondition implements ConditionType<BlockCtx, EmptyCfg> {

    @Override
    public MapCodec<EmptyCfg> codec() {
        return MapCodec.unit(EmptyCfg.INSTANCE);
    }

    @Override
    public boolean test(EmptyCfg cfg, BlockCtx ctx) {
        Entity actor = ctx.actor();
        if (actor == null) return false;
        BlockPos on = OnBlockCondition.standingOn(actor);
        return on != null && on.equals(ctx.pos());
    }
}
