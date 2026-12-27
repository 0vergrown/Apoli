package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.entity.sleep.BedlessSleep;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;

public final class SleepAction implements ActionType<EntityCtx, SleepAction.Cfg> {
    public record Cfg(boolean replaceSpawnPoint, boolean force) {}

    @Override
    public MapCodec<Cfg> codec() {
        return AliasingMapCodec.wrap(RecordCodecBuilder.<Cfg>mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("replace_spawn_point", false).forGetter(Cfg::replaceSpawnPoint),
            Codec.BOOL.optionalFieldOf("force", false).forGetter(Cfg::force)
        ).apply(i, Cfg::new)), Map.of("set_spawn_point", "replace_spawn_point"));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        if (!(ctx.raw() instanceof LivingEntity entity) || !(entity.level() instanceof ServerLevel level)) return;
        BedlessSleep.start(entity, level, cfg.replaceSpawnPoint, cfg.force);
    }
}
