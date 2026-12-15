package dev.overgrown.apoli.action.builtin.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.codec.IdCodecs;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.EntityCondition;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.Space;
import dev.overgrown.apoli.entity.PendingTeleports;
import dev.overgrown.apoli.entity.TeleportHelper;
import dev.overgrown.apoli.power.builtin.PreventTeleportHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class TeleportAction implements ActionType<EntityCtx, TeleportAction.Cfg> {
    public record Cfg(
        Expression x,
        Expression y,
        Expression z,
        boolean relative,
        Space space,
        Optional<ResourceLocation> dimension,
        Optional<Expression> yaw,
        Optional<Expression> pitch,
        Optional<BlockCondition> landingBlockCondition,
        Optional<EntityCondition> landingCondition,
        boolean loadedChunksOnly,
        Optional<EntityAction> beforeAction,
        Optional<EntityAction> successAction,
        Optional<EntityAction> failAction,
        Optional<Surface> heightmap,
        boolean waitForChunks
    ) {}

    public enum Surface implements StringRepresentable {
        WORLD_SURFACE("world_surface", Heightmap.Types.WORLD_SURFACE),
        MOTION_BLOCKING("motion_blocking", Heightmap.Types.MOTION_BLOCKING),
        MOTION_BLOCKING_NO_LEAVES("motion_blocking_no_leaves", Heightmap.Types.MOTION_BLOCKING_NO_LEAVES),
        OCEAN_FLOOR("ocean_floor", Heightmap.Types.OCEAN_FLOOR);

        public static final Codec<Surface> CODEC = StringRepresentable.fromEnum(Surface::values);
        private final String name;
        private final Heightmap.Types type;

        Surface(String name, Heightmap.Types type) {
            this.name = name;
            this.type = type;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return dev.overgrown.apoli.alias.AliasingMapCodec.<Cfg>wrap(
            RecordCodecBuilder.mapCodec(i -> i.group(
                Expression.FLOAT_OR_EXPR.optionalFieldOf("x", Expression.constant(0)).forGetter(Cfg::x),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("y", Expression.constant(0)).forGetter(Cfg::y),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("z", Expression.constant(0)).forGetter(Cfg::z),
                Codec.BOOL.optionalFieldOf("relative", true).forGetter(Cfg::relative),
                Space.CODEC.optionalFieldOf("space", Space.WORLD).forGetter(Cfg::space),
                IdCodecs.ID.optionalFieldOf("dimension").forGetter(Cfg::dimension),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("yaw").forGetter(Cfg::yaw),
                Expression.FLOAT_OR_EXPR.optionalFieldOf("pitch").forGetter(Cfg::pitch),
                LoggedOptionalField.strict("landing_block_condition", BlockCondition.CODEC).forGetter(Cfg::landingBlockCondition),
                LoggedOptionalField.strict("landing_condition", EntityCondition.CODEC).forGetter(Cfg::landingCondition),
                Codec.BOOL.optionalFieldOf("loaded_chunks_only", true).forGetter(Cfg::loadedChunksOnly),
                LoggedOptionalField.of("before_action", EntityAction.CODEC).forGetter(Cfg::beforeAction),
                LoggedOptionalField.of("success_action", EntityAction.CODEC).forGetter(Cfg::successAction),
                LoggedOptionalField.of("fail_action", EntityAction.CODEC).forGetter(Cfg::failAction),
                Surface.CODEC.optionalFieldOf("heightmap").forGetter(Cfg::heightmap),
                Codec.BOOL.optionalFieldOf("wait_for_chunks", false).forGetter(Cfg::waitForChunks)
            ).apply(i, Cfg::new)),
            java.util.Map.of("relative_to_position", "relative"));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity entity = ctx.raw();
        if (entity == null) return;
        ServerLevel level = TeleportHelper.level(entity, cfg.dimension);
        if (level == null) {
            cfg.failAction.ifPresent(a -> a.run(ctx));
            return;
        }

        Vec3 raw = new Vec3(cfg.x.eval(entity), cfg.y.eval(entity), cfg.z.eval(entity));
        Vec3 destination = cfg.relative
            ? entity.position().add(cfg.space.toGlobal(entity, raw))
            : raw;
        double offset = raw.y;

        if (!PendingTeleports.ready(level, destination.x, destination.z)) {
            if (cfg.waitForChunks) {
                PendingTeleports.await(entity, level, destination.x, destination.z,
                    () -> arrive(cfg, entity, level, destination, offset),
                    () -> cfg.failAction.ifPresent(a -> a.run(EntityCtx.of(entity, entity.level()))));
                return;
            }
            if (cfg.loadedChunksOnly && !TeleportHelper.chunkLoaded(level, destination.x, destination.z)) {
                cfg.failAction.ifPresent(a -> a.run(ctx));
                return;
            }
        }
        arrive(cfg, entity, level, destination, offset);
    }

    private static void arrive(Cfg cfg, Entity entity, ServerLevel level, Vec3 destination, double offset) {
        EntityCtx ctx = EntityCtx.of(entity, entity.level());
        double x = destination.x;
        double y = destination.y;
        double z = destination.z;
        if (cfg.heightmap.isPresent()) {
            int blockX = Mth.floor(x);
            int blockZ = Mth.floor(z);
            int surface = level.getChunk(blockX >> 4, blockZ >> 4)
                .getHeight(cfg.heightmap.get().type, blockX & 15, blockZ & 15) + 1;
            if (surface <= level.getMinBuildHeight()) {
                cfg.failAction.ifPresent(a -> a.run(ctx));
                return;
            }
            y = surface + offset;
        }
        if (!TeleportHelper.landingAllowed(entity, level, x, y, z, cfg.landingBlockCondition, cfg.landingCondition)) {
            cfg.failAction.ifPresent(a -> a.run(ctx));
            return;
        }

        float yaw = cfg.yaw.map(e -> (float) e.eval(entity)).orElse(entity.getYRot());
        float pitch = cfg.pitch.map(e -> (float) e.eval(entity)).orElse(entity.getXRot());
        if (cfg.beforeAction.isPresent()) {
            if (PreventTeleportHandler.prevented(entity, level != entity.level())) {
                cfg.failAction.ifPresent(a -> a.run(ctx));
                return;
            }
            cfg.beforeAction.get().run(ctx);
            if (entity.isRemoved()) return;
        }
        Entity moved = TeleportHelper.teleport(entity, level, x, y, z, yaw, pitch);
        if (moved == null) {
            cfg.failAction.ifPresent(a -> a.run(ctx));
            return;
        }
        cfg.successAction.ifPresent(a -> a.run(new EntityCtx(moved, moved.level())));
    }
}
