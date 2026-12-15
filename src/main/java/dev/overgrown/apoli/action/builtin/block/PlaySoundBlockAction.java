package dev.overgrown.apoli.action.builtin.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.entity.PlaySoundAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.sound.Sounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.Optional;

public final class PlaySoundBlockAction implements ActionType<BlockCtx, PlaySoundBlockAction.Cfg> {
    public record Cfg(ResourceLocation sound, PlaySoundAction.Category category, float volume, float pitch,
                      Optional<Expression> index) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            IdCodecs.ID.fieldOf("sound").forGetter(Cfg::sound),
            PlaySoundAction.Category.CODEC.optionalFieldOf("category", PlaySoundAction.Category.BLOCK).forGetter(Cfg::category),
            Codec.FLOAT.optionalFieldOf("volume", 1.0f).forGetter(Cfg::volume),
            Codec.FLOAT.optionalFieldOf("pitch", 1.0f).forGetter(Cfg::pitch),
            Expression.INT_OR_EXPR.optionalFieldOf("index").forGetter(Cfg::index)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, BlockCtx ctx) {
        int index = cfg.index.isPresent() ? cfg.index.get().evalInt(ctx.actor()) : -1;
        SoundEvent event = index >= 0 ? Sounds.variant(cfg.sound, index) : Sounds.event(cfg.sound);
        BlockPos pos = ctx.pos();
        ctx.level().playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, event,
            cfg.category.vanilla(), cfg.volume, cfg.pitch);
    }
}
