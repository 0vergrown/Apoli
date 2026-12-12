package dev.overgrown.apoli.action.builtin.bientity;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.UseSimulation;
import dev.overgrown.apoli.condition.context.BiEntityCtx;

public final class UseBiEntityAction implements ActionType<BiEntityCtx, UseSimulation.Cfg> {
    @Override
    public MapCodec<UseSimulation.Cfg> codec() {
        return UseSimulation.CFG_CODEC;
    }

    @Override
    public void run(UseSimulation.Cfg cfg, BiEntityCtx ctx) {
        if (ctx.actor() != null && ctx.target() != null) UseSimulation.onEntity(ctx.actor(), ctx.target(), cfg);
    }
}
