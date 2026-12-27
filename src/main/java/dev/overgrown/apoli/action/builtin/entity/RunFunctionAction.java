package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.FunctionCall;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.builtin.FunctionPower;

public final class RunFunctionAction implements ActionType<EntityCtx, FunctionCall> {

    @Override
    public MapCodec<FunctionCall> codec() {
        return FunctionCall.CODEC;
    }

    @Override
    public void run(FunctionCall call, EntityCtx ctx) {
        Power power = call.power();
        if (power == null || (power.condition().isPresent() && !power.condition().get().test(ctx))) return;
        FunctionPower.run(call.function(), (FunctionPower.Cfg) power.config(), call.evaluate(ctx.entity(), ctx.level()), ctx);
    }
}
