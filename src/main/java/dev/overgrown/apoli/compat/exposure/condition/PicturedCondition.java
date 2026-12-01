package dev.overgrown.apoli.compat.exposure.condition;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.compat.exposure.action.PictureAction;
import dev.overgrown.apoli.condition.ConditionType;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.data.ItemSlot;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.world.entity.Entity;

public final class PicturedCondition implements ConditionType<BiEntityCtx, PicturedCondition.Cfg> {
    public record Cfg(ItemSlot slot) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("slot", ItemSlot.CODEC, PictureAction.MAINHAND).forGetter(Cfg::slot)
        ).apply(i, Cfg::new));
    }

    @Override
    public boolean test(Cfg cfg, BiEntityCtx ctx) {
        Entity actor = ctx.rawActor();
        Entity target = ctx.rawTarget();
        if (actor == null || target == null) return false;
        Frame frame = Pictures.frameIn(actor, cfg.slot());
        return frame != null && Pictures.shows(frame, target);
    }
}
