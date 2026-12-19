package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.alias.AliasingMapCodec;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.Space;
import dev.overgrown.apoli.entity.SavedLocations;
import dev.overgrown.apoli.strings.StrFill;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;

public final class BlockActionAtAction implements ActionType<EntityCtx, BlockActionAtAction.Cfg> {
    public record Cfg(
        BlockAction blockAction,
        Optional<String> location,
        Expression x,
        Expression y,
        Expression z,
        boolean relative,
        Space space,
        boolean loadedChunksOnly
    ) {}

    @Override
    public MapCodec<Cfg> codec() {
        return AliasingMapCodec.wrap(
            RecordCodecBuilder.mapCodec(i -> i.group(
                BlockAction.CODEC.fieldOf("block_action").forGetter(Cfg::blockAction),
                Codec.STRING.optionalFieldOf("location").forGetter(Cfg::location),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("x", Expression.constant(0)).forGetter(Cfg::x),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("y", Expression.constant(0)).forGetter(Cfg::y),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("z", Expression.constant(0)).forGetter(Cfg::z),
                Codec.BOOL.optionalFieldOf("relative", true).forGetter(Cfg::relative),
                Space.CODEC.optionalFieldOf("space", Space.WORLD).forGetter(Cfg::space),
                Codec.BOOL.optionalFieldOf("loaded_chunks_only", true).forGetter(Cfg::loadedChunksOnly)
            ).apply(i, Cfg::new)),
            Map.of("relative_to_position", "relative"));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (entity == null) return;
        Vec3 offset = new Vec3(cfg.x.eval(entity), cfg.y.eval(entity), cfg.z.eval(entity));
        Level level;
        Vec3 target;
        if (cfg.location.isPresent()) {
            if (!(entity.level() instanceof ServerLevel current)) return;
            SavedLocations locations = SavedLocations.of(entity);
            if (locations == null) return;
            SavedLocations.Location saved = locations.get(entity.getUUID(), StrFill.text(cfg.location.get(), entity, ctx.level()));
            if (saved == null) return;
            ServerLevel savedLevel = current.getServer().getLevel(saved.dimension());
            if (savedLevel == null) return;
            level = savedLevel;
            target = cfg.relative
                ? new Vec3(saved.x(), saved.y(), saved.z()).add(cfg.space.toGlobal(entity, offset, saved.yaw(), saved.pitch()))
                : offset;
        } else {
            level = ctx.level();
            target = cfg.relative ? entity.position().add(cfg.space.toGlobal(entity, offset)) : offset;
        }
        BlockPos pos = BlockPos.containing(target);
        if (cfg.loadedChunksOnly && !level.hasChunkAt(pos)) return;
        cfg.blockAction.run(new BlockCtx(pos, level.getBlockState(pos), level, entity));
    }
}
