package dev.overgrown.apoli.compat.exposure.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.exposure.PictureUpdates;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Expression;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Optional;

public final class UpdatePictureAction implements ActionType<ItemCtx, UpdatePictureAction.Cfg> {
    public record Cfg(Expression index, boolean all, Expression delay, Optional<EntityAction> successAction,
                      Optional<EntityAction> failAction) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("index", Expression.INT_OR_EXPR, Expression.constant(0)).forGetter(Cfg::index),
            Codec.BOOL.optionalFieldOf("all", false).forGetter(Cfg::all),
            LoggedOptionalField.of("delay", Expression.INT_OR_EXPR, PictureAction.UPDATE_DELAY).forGetter(Cfg::delay),
            LoggedOptionalField.strict("success_action", EntityAction.CODEC).forGetter(Cfg::successAction),
            LoggedOptionalField.strict("fail_action", EntityAction.CODEC).forGetter(Cfg::failAction)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, ItemCtx ctx) {
        if (!(ctx.level() instanceof ServerLevel level)) return;
        LivingEntity holder = ctx.holder();
        List<Frame> frames = Pictures.frames(ctx.stack(), cfg.all(), cfg.index().evalInt(holder));
        if (frames.isEmpty()) run(cfg.failAction(), holder);
        for (Frame frame : frames) {
            PictureUpdates.update(holder, level.getServer(), frame, cfg.delay().evalInt(holder),
                () -> run(cfg.successAction(), holder), () -> run(cfg.failAction(), holder));
        }
    }

    private static void run(Optional<EntityAction> action, LivingEntity holder) {
        if (holder != null && !holder.isRemoved()) action.ifPresent(then -> then.run(new EntityCtx(holder, holder.level())));
    }
}
