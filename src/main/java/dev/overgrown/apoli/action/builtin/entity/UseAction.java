package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.UseSimulation;
import dev.overgrown.apoli.condition.context.EntityCtx;

public final class UseAction implements ActionType<EntityCtx, UseSimulation.Cfg> {
    @Override
    public MapCodec<UseSimulation.Cfg> codec() {
        return UseSimulation.CFG_CODEC;
    }

    @Override
    public void run(UseSimulation.Cfg cfg, EntityCtx ctx) {
        if (ctx.entity() != null) UseSimulation.inAir(ctx.entity(), cfg);
    }
}
