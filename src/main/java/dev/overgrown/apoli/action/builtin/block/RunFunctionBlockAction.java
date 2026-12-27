package dev.overgrown.apoli.action.builtin.block;

import com.mojang.serialization.MapCodec;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.FunctionCall;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.power.Power;
import dev.overgrown.apoli.power.builtin.FunctionPower;
import net.minecraft.world.entity.Entity;

public final class RunFunctionBlockAction implements ActionType<BlockCtx, FunctionCall> {

    @Override
    public MapCodec<FunctionCall> codec() {
        return FunctionCall.CODEC;
    }

    @Override
    public void run(FunctionCall call, BlockCtx ctx) {
        Power power = call.power();
        if (power == null) return;
        Entity actor = ctx.actor();
        if (power.condition().isPresent()
            && (actor == null || !power.condition().get().test(EntityCtx.of(actor, actor.level())))) return;
        FunctionPower.run(call.function(), (FunctionPower.Cfg) power.config(), call.evaluate(actor, ctx.level()), ctx);
    }
}
