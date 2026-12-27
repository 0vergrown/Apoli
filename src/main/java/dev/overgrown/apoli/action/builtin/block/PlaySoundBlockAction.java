package dev.overgrown.apoli.action.builtin.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.builtin.entity.PlaySoundAction;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.SoundSpec;
import dev.overgrown.apoli.sound.Sounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PlaySoundBlockAction implements ActionType<BlockCtx, PlaySoundBlockAction.Cfg> {
    public record Cfg(List<SoundSpec> sounds, PlaySoundAction.Category category, Expression volume, Expression pitch,
                      Optional<Expression> index) {}

    @Override
    public MapCodec<Cfg> codec() {
        return AliasingMapCodec.wrap(RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
            SoundSpec.LIST_OR_SINGLE.fieldOf("sound").forGetter(Cfg::sounds),
            LoggedOptionalField.of("category", PlaySoundAction.Category.CODEC, PlaySoundAction.Category.BLOCK).forGetter(Cfg::category),
            LoggedOptionalField.of("volume", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Cfg::volume),
            LoggedOptionalField.of("pitch", Expression.FLOAT_OR_EXPR, Expression.constant(1.0)).forGetter(Cfg::pitch),
            LoggedOptionalField.of("index", Expression.INT_OR_EXPR).forGetter(Cfg::index)
        ).apply(i, Cfg::new)), Map.of("sounds", "sound"));
    }

    @Override
    public void run(Cfg cfg, BlockCtx ctx) {
        Entity actor = ctx.actor();
        BlockPos pos = ctx.pos();
        List<SoundSpec> sounds = cfg.sounds;
        for (int i = 0; i < sounds.size(); i++) {
            SoundSpec spec = sounds.get(i);
            ResourceLocation sound = spec.sound();
            int index = spec.indexOr(cfg.index, actor);
            SoundEvent event = index >= 0 ? Sounds.variant(sound, index) : Sounds.event(sound);
            ctx.level().playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, event,
                spec.category().orElse(cfg.category).vanilla(), spec.volumeOr(cfg.volume, actor), spec.pitchOr(cfg.pitch, actor));
        }
    }
}
