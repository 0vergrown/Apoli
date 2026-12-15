package dev.overgrown.apoli.action.builtin.entity;

import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.util.BlockClips;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.compat.sable.SableSubLevels;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ExprVector;
import dev.overgrown.apoli.data.FluidHandling;
import dev.overgrown.apoli.data.ParticleEffect;
import dev.overgrown.apoli.data.RayParticles;
import dev.overgrown.apoli.data.ShapeType;
import dev.overgrown.apoli.data.Space;
import dev.overgrown.apoli.data.Vector;
import dev.overgrown.apoli.dev.DevMode;
import dev.overgrown.apoli.dev.DevParticles;
import dev.overgrown.apoli.util.InteractionRange;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class RaycastAction implements ActionType<EntityCtx, RaycastAction.Cfg> {
    public record Cfg(Params params, Aim aim, Hooks hooks, Optional<Cfg> chain) {}

    public enum ChainDirection implements StringRepresentable {
        FORWARD("forward"),
        REFLECT("reflect"),
        CUSTOM("custom");

        public static final Codec<ChainDirection> CODEC = StringRepresentable.fromEnum(ChainDirection::values);
        private final String name;
        ChainDirection(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Params(
        Optional<Expression> distance,
        boolean block,
        boolean entity,
        ShapeType shapeType,
        FluidHandling fluidHandling,
        Space space,
        Optional<Vector> direction,
        Optional<ParticleEffect> particle,
        Expression spacing,
        Optional<Expression> entityDistance,
        Optional<Expression> blockDistance,
        Optional<ExprVector> radius,
        Optional<Expression> coneAngle,
        ChainDirection chainDirection
    ) {}

    public record Aim(
        boolean pierce,
        Optional<Boolean> pierceBlocks,
        Optional<Boolean> pierceEntities,
        boolean aimAtTarget,
        boolean stopAtTarget
    ) {
        public boolean piercesBlocks() {
            return pierceBlocks.orElse(pierce);
        }

        public boolean piercesEntities() {
            return pierceEntities.orElse(pierce);
        }
    }

    public record Hooks(
        Optional<BiEntityCondition> bientityCondition,
        Optional<BlockCondition> blockCondition,
        Optional<BiEntityAction> bientityAction,
        Optional<BlockAction> blockAction,
        Optional<EntityAction> beforeAction,
        Optional<EntityAction> hitAction,
        Optional<EntityAction> missAction,
        Optional<String> commandAtHit,
        Optional<Expression> commandHitOffset,
        Optional<String> commandAlongRay,
        Expression commandStep,
        boolean commandAlongRayOnlyOnHit
    ) {}

    private record EntityHit(Entity target, Vec3 pos, double distSq) {}

    private static final int SLOT_DISTANCE = dev.overgrown.apoli.data.expr.ExprContext.slot("distance");
    private static final int SLOT_HIT_X = dev.overgrown.apoli.data.expr.ExprContext.slot("hit_x");
    private static final int SLOT_HIT_Y = dev.overgrown.apoli.data.expr.ExprContext.slot("hit_y");
    private static final int SLOT_HIT_Z = dev.overgrown.apoli.data.expr.ExprContext.slot("hit_z");
    private static final int SLOT_COUNT = dev.overgrown.apoli.data.expr.ExprContext.slot("count");
    private static final int SLOT_INDEX = dev.overgrown.apoli.data.expr.ExprContext.slot("index");

    private static final class Scope implements AutoCloseable {
        private final double distance;
        private final double hitX;
        private final double hitY;
        private final double hitZ;
        private final double count;
        private final double index;

        private Scope(Vec3 origin, Vec3 hit, int count, int index) {
            this.distance = dev.overgrown.apoli.data.expr.ExprContext.push(SLOT_DISTANCE, origin.distanceTo(hit));
            this.hitX = dev.overgrown.apoli.data.expr.ExprContext.push(SLOT_HIT_X, hit.x);
            this.hitY = dev.overgrown.apoli.data.expr.ExprContext.push(SLOT_HIT_Y, hit.y);
            this.hitZ = dev.overgrown.apoli.data.expr.ExprContext.push(SLOT_HIT_Z, hit.z);
            this.count = dev.overgrown.apoli.data.expr.ExprContext.push(SLOT_COUNT, count);
            this.index = dev.overgrown.apoli.data.expr.ExprContext.push(SLOT_INDEX, index);
        }

        @Override
        public void close() {
            dev.overgrown.apoli.data.expr.ExprContext.pop(SLOT_DISTANCE, distance);
            dev.overgrown.apoli.data.expr.ExprContext.pop(SLOT_HIT_X, hitX);
            dev.overgrown.apoli.data.expr.ExprContext.pop(SLOT_HIT_Y, hitY);
            dev.overgrown.apoli.data.expr.ExprContext.pop(SLOT_HIT_Z, hitZ);
            dev.overgrown.apoli.data.expr.ExprContext.pop(SLOT_COUNT, count);
            dev.overgrown.apoli.data.expr.ExprContext.pop(SLOT_INDEX, index);
        }
    }

    private static final int MAX_CHAIN_DEPTH = 32;
    private static final int MAX_PIERCED_BLOCKS = 128;
    private static final int MAX_MARKED_BLOCKS = 16;

    private static final MapCodec<Params> PARAMS = RecordCodecBuilder.mapCodec(i -> i.group(
        Expression.FLOAT_OR_EXPR.optionalFieldOf("distance").forGetter(Params::distance),
        Codec.BOOL.optionalFieldOf("block", true).forGetter(Params::block),
        Codec.BOOL.optionalFieldOf("entity", true).forGetter(Params::entity),
        ShapeType.CODEC.optionalFieldOf("shape_type", ShapeType.VISUAL).forGetter(Params::shapeType),
        FluidHandling.CODEC.optionalFieldOf("fluid_handling", FluidHandling.ANY).forGetter(Params::fluidHandling),
        Space.CODEC.optionalFieldOf("space", Space.WORLD).forGetter(Params::space),
        Vector.CODEC.optionalFieldOf("direction").forGetter(Params::direction),
        ParticleEffect.CODEC.optionalFieldOf("particle").forGetter(Params::particle),
        Expression.FLOAT_OR_EXPR.optionalFieldOf("spacing", Expression.constant(0.5f)).forGetter(Params::spacing),
        Expression.FLOAT_OR_EXPR.optionalFieldOf("entity_distance").forGetter(Params::entityDistance),
        Expression.FLOAT_OR_EXPR.optionalFieldOf("block_distance").forGetter(Params::blockDistance),
        ExprVector.SCALAR_OR_VECTOR.optionalFieldOf("radius").forGetter(Params::radius),
        Expression.FLOAT_OR_EXPR.optionalFieldOf("cone_angle").forGetter(Params::coneAngle),
        ChainDirection.CODEC.optionalFieldOf("chain_direction", ChainDirection.FORWARD).forGetter(Params::chainDirection)
    ).apply(i, Params::new));

    private static final MapCodec<Aim> AIM = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.BOOL.optionalFieldOf("pierce", false).forGetter(Aim::pierce),
        Codec.BOOL.optionalFieldOf("pierce_blocks").forGetter(Aim::pierceBlocks),
        Codec.BOOL.optionalFieldOf("pierce_entities").forGetter(Aim::pierceEntities),
        Codec.BOOL.optionalFieldOf("aim_at_target", true).forGetter(Aim::aimAtTarget),
        Codec.BOOL.optionalFieldOf("stop_at_target", true).forGetter(Aim::stopAtTarget)
    ).apply(i, Aim::new));

    private static final MapCodec<Hooks> HOOKS = RecordCodecBuilder.mapCodec(i -> i.group(
        dev.overgrown.apoli.codec.LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Hooks::bientityCondition),
        dev.overgrown.apoli.codec.LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Hooks::blockCondition),
        dev.overgrown.apoli.codec.LoggedOptionalField.of("bientity_action", BiEntityAction.CODEC).forGetter(Hooks::bientityAction),
        dev.overgrown.apoli.codec.LoggedOptionalField.of("block_action", BlockAction.CODEC).forGetter(Hooks::blockAction),
        dev.overgrown.apoli.codec.LoggedOptionalField.of("before_action", EntityAction.CODEC).forGetter(Hooks::beforeAction),
        dev.overgrown.apoli.codec.LoggedOptionalField.of("hit_action", EntityAction.CODEC).forGetter(Hooks::hitAction),
        dev.overgrown.apoli.codec.LoggedOptionalField.of("miss_action", EntityAction.CODEC).forGetter(Hooks::missAction),
        Codec.STRING.optionalFieldOf("command_at_hit").forGetter(Hooks::commandAtHit),
        Expression.FLOAT_OR_EXPR.optionalFieldOf("command_hit_offset").forGetter(Hooks::commandHitOffset),
        Codec.STRING.optionalFieldOf("command_along_ray").forGetter(Hooks::commandAlongRay),
        Expression.FLOAT_OR_EXPR.optionalFieldOf("command_step", Expression.constant(1.0f)).forGetter(Hooks::commandStep),
        Codec.BOOL.optionalFieldOf("command_along_ray_only_on_hit", false).forGetter(Hooks::commandAlongRayOnlyOnHit)
    ).apply(i, Hooks::new));

    private static MapCodec<Cfg> buildCodec(Codec<Cfg> chainCodec) {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            PARAMS.forGetter(Cfg::params),
            AIM.forGetter(Cfg::aim),
            HOOKS.forGetter(Cfg::hooks),
            chainCodec.optionalFieldOf("chain").forGetter(Cfg::chain)
        ).apply(i, Cfg::new));
    }

    private static final Codec<Cfg> CHAIN_CODEC =
        new dev.overgrown.apoli.codec.LazyCodec<>(() -> buildCodec(RaycastAction.chainCodec()).codec());

    private static Codec<Cfg> chainCodec() {
        return CHAIN_CODEC;
    }

    public static final MapCodec<Cfg> CONFIG_CODEC = buildCodec(CHAIN_CODEC);

    @Override
    public MapCodec<Cfg> codec() {
        return CONFIG_CODEC;
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        cast(cfg, ctx, null, ctx.entity().getEyePosition(), null, null, 0);
    }

    public static void runTowards(Cfg cfg, EntityCtx ctx, Entity target) {
        cast(cfg, ctx, target, ctx.entity().getEyePosition(), null, null, 0);
    }

    public static @Nullable Vec3 entityHit(Entity candidate, Vec3 origin, Vec3 dir, Vec3 end, double range,
                                           double rx, double ry, double rz, boolean cone, double coneCos) {
        if (cone) {
            AABB box = candidate.getBoundingBox();
            Vec3 center = box.getCenter();
            if (box.contains(origin)) return center;
            double along = Mth.clamp((center.x - origin.x) * dir.x + (center.y - origin.y) * dir.y
                + (center.z - origin.z) * dir.z, 0.0, range);
            double nx = Mth.clamp(origin.x + dir.x * along, box.minX, box.maxX) - origin.x;
            double ny = Mth.clamp(origin.y + dir.y * along, box.minY, box.maxY) - origin.y;
            double nz = Mth.clamp(origin.z + dir.z * along, box.minZ, box.maxZ) - origin.z;
            double dist = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (dist > range) return null;
            if (dist > 1.0e-4 && (nx * dir.x + ny * dir.y + nz * dir.z) / dist < coneCos
                && box.clip(origin, end).isEmpty()) return null;
            return center;
        }
        AABB targetBox = Math.max(rx, Math.max(ry, rz)) > 0
            ? candidate.getBoundingBox().inflate(rx, ry, rz)
            : candidate.getBoundingBox();
        if (targetBox.contains(origin)) return origin;
        return targetBox.clip(origin, end).orElse(null);
    }

    private static float blockDistance(Entity source, Params params) {
        if (params.blockDistance.isPresent()) return (float) params.blockDistance.get().eval(source);
        if (params.distance.isPresent()) return (float) params.distance.get().eval(source);
        return (float) InteractionRange.block(source);
    }

    private static float entityDistance(Entity source, Params params) {
        if (params.entityDistance.isPresent()) return (float) params.entityDistance.get().eval(source);
        if (params.distance.isPresent()) return (float) params.distance.get().eval(source);
        return (float) InteractionRange.entity(source);
    }

    private static void cast(Cfg cfg, EntityCtx ctx, @Nullable Entity aimTarget, Vec3 origin,
                             @Nullable Vec3 incomingDir, @Nullable Vec3 incomingNormal, int depth) {
        if (depth > MAX_CHAIN_DEPTH) return;
        Entity source = ctx.entity();
        Level level = ctx.level();
        cfg.hooks.beforeAction.ifPresent(a -> a.run(ctx));

        boolean aiming = aimTarget != null && cfg.aim.aimAtTarget && incomingDir == null
            && cfg.params.direction.isEmpty();
        Vec3 dir = aiming
            ? aimTarget.getBoundingBox().getCenter().subtract(origin)
            : resolveDirection(cfg, source, incomingDir, incomingNormal);
        if (dir.lengthSqr() < 1.0e-6) dir = source.getViewVector(1f);
        double gap = aiming ? dir.length() : 0.0;
        dir = dir.normalize();

        float baseBlockDist = blockDistance(source, cfg.params);
        float baseEntityDist = entityDistance(source, cfg.params);
        boolean clampToTarget = aiming && cfg.aim.stopAtTarget;
        float blockDist = clampToTarget ? (float) gap : baseBlockDist;
        float entityDist = clampToTarget ? (float) gap : baseEntityDist;
        boolean pierceBlocks = cfg.aim.piercesBlocks();
        boolean pierceEntities = cfg.aim.piercesEntities();
        boolean drawing = DevMode.any() && level instanceof ServerLevel;
        List<BlockPos> piercedBlocks = drawing && pierceBlocks ? new ArrayList<>(4) : null;
        List<Entity> hitEntities = drawing ? new ArrayList<>(4) : null;

        BlockHitResult blockHit = null;
        Vec3 blockHitPos = null;
        SableSubLevels.Frame blockHitFrame = null;
        if (cfg.params.block) {
            Vec3 to = origin.add(dir.scale(blockDist));
            if (pierceBlocks) {

                Vec3 from = origin;
                for (int guard = 0; guard < MAX_PIERCED_BLOCKS; guard++) {
                    BlockHitResult hit = BlockClips.clipBypassingSelectionLock(level, new ClipContext(from, to, cfg.params.shapeType.vanilla(),
                        cfg.params.fluidHandling.vanilla(), source));
                    if (hit.getType() == HitResult.Type.MISS) break;
                    SableSubLevels.Frame frame = SableSubLevels.frameAt(level, hit.getLocation());
                    Vec3 hitPos = frame == null ? hit.getLocation() : frame.toWorld(hit.getLocation());
                    if (hitPos == null) break;
                    if (blockHit == null) {
                        blockHit = hit;
                        blockHitPos = hitPos;
                        blockHitFrame = frame;
                    }
                    BlockPos pos = hit.getBlockPos();
                    BlockState state = level.getBlockState(pos);
                    BlockCtx blockCtx = new BlockCtx(pos, state, level, source, hit.getLocation());
                    if (cfg.hooks.blockCondition.isEmpty() || cfg.hooks.blockCondition.get().test(blockCtx)) {
                        if (cfg.hooks.blockAction.isPresent()) {
                            try (Scope scope = new Scope(origin, hitPos, 1, guard)) {
                                cfg.hooks.blockAction.get().run(blockCtx);
                            }
                        }
                        if (piercedBlocks != null && piercedBlocks.size() < MAX_MARKED_BLOCKS) piercedBlocks.add(pos);
                    }

                    double exitT = frame == null
                        ? cellExitT(origin, dir, pos, blockDist)
                        : subLevelCellExitT(frame, origin, dir, pos, blockDist);
                    if (exitT >= blockDist) break;
                    from = origin.add(dir.scale(exitT + 1.0e-3));
                }
            } else {
                BlockHitResult hit = BlockClips.clipBypassingSelectionLock(level, new ClipContext(origin, to, cfg.params.shapeType.vanilla(),
                    cfg.params.fluidHandling.vanilla(), source));
                if (hit.getType() != HitResult.Type.MISS) {
                    SableSubLevels.Frame frame = SableSubLevels.frameAt(level, hit.getLocation());
                    Vec3 hitPos = frame == null ? hit.getLocation() : frame.toWorld(hit.getLocation());
                    if (hitPos != null) {
                        blockHit = hit;
                        blockHitPos = hitPos;
                        blockHitFrame = frame;
                    }
                }
            }
        }
        double blockHitDistSq = blockHit != null ? origin.distanceToSqr(blockHitPos) : Double.POSITIVE_INFINITY;

        double rx = 0.0;
        double ry = 0.0;
        double rz = 0.0;
        if (cfg.params.radius.isPresent()) {
            Vector radius = cfg.params.radius.get().resolve(source);
            rx = radius.x();
            ry = radius.y();
            rz = radius.z();
        }
        double maxRadius = Math.max(rx, Math.max(ry, rz));

        boolean anyEntityHit = false;
        Vec3 nearestEntityHit = null;
        double nearestEntityHitDistSq = Double.POSITIVE_INFINITY;
        boolean coneMode = cfg.params.coneAngle.isPresent();
        double coneAngle = coneMode ? cfg.params.coneAngle.get().eval(source) : -1.0;
        double coneCos = coneMode ? Math.cos(Math.toRadians(coneAngle)) : -1.0;
        if (cfg.params.entity) {
            Vec3 endE = origin.add(dir.scale(entityDist));
            AABB box = coneMode
                ? AABB.ofSize(origin, entityDist * 2.0, entityDist * 2.0, entityDist * 2.0)
                : new AABB(origin, endE).inflate(1.0 + maxRadius);
            List<Entity> candidates = level.getEntities(source, box, e ->
                e != source && e.isPickable());
            List<EntityHit> hits = new ArrayList<>();
            for (Entity cand : candidates) {
                Vec3 hitPos = entityHit(cand, origin, dir, endE, entityDist, rx, ry, rz, coneMode, coneCos);
                if (hitPos == null) continue;
                double dSq = origin.distanceToSqr(hitPos);
                if (!pierceBlocks && dSq > blockHitDistSq) continue;
                hits.add(new EntityHit(cand, hitPos, dSq));
            }
            hits.sort(Comparator.comparingDouble(EntityHit::distSq));
            int hitIndex = 0;
            for (EntityHit hit : hits) {
                if (cfg.hooks.bientityCondition.isPresent()
                    && !cfg.hooks.bientityCondition.get().test(new BiEntityCtx(source, hit.target(), level))) continue;
                if (hitEntities != null) hitEntities.add(hit.target());
                if (cfg.hooks.bientityAction.isPresent()) {
                    try (Scope scope = new Scope(origin, hit.pos(), hits.size(), hitIndex)) {
                        cfg.hooks.bientityAction.get().run(new BiEntityCtx(source, hit.target(), level));
                    }
                }
                hitIndex++;
                if (!anyEntityHit) {
                    anyEntityHit = true;
                    nearestEntityHit = hit.pos();
                    nearestEntityHitDistSq = hit.distSq();
                }
                if (!pierceEntities) break;
            }
        }

        boolean entityStops = anyEntityHit && !pierceEntities && nearestEntityHitDistSq <= blockHitDistSq;
        Vec3 rayEnd;
        if (entityStops) {
            rayEnd = nearestEntityHit;
        } else if (blockHit != null && !pierceBlocks) {
            rayEnd = blockHitPos;
        } else {
            rayEnd = origin.add(dir.scale(blockDist));
        }

        if (drawing) {
            outline((ServerLevel) level, cfg, origin, dir, rayEnd, blockDist, entityDist, rx, ry, rz, coneAngle,
                blockHit, blockHitDistSq, piercedBlocks, hitEntities);
        }

        boolean anyHit = anyEntityHit || blockHit != null;
        if (blockHit != null && !entityStops && !pierceBlocks) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            BlockCtx blockCtx = new BlockCtx(pos, state, level, source, blockHit.getLocation());
            if (cfg.hooks.blockCondition.isEmpty() || cfg.hooks.blockCondition.get().test(blockCtx)) {
                if (cfg.hooks.blockAction.isPresent()) {
                    try (Scope scope = new Scope(origin, blockHitPos, 1, 0)) {
                        cfg.hooks.blockAction.get().run(blockCtx);
                    }
                }
            }
        }

        if (cfg.hooks.hitAction.isPresent() || cfg.hooks.missAction.isPresent()) {
            try (Scope scope = new Scope(origin, rayEnd, anyEntityHit ? 1 : 0, 0)) {
                if (anyHit) cfg.hooks.hitAction.ifPresent(a -> a.run(ctx));
                else cfg.hooks.missAction.ifPresent(a -> a.run(ctx));
            }
        }

        if (level instanceof ServerLevel serverLevel && cfg.params.particle.isPresent()) {
            ParticleOptions opts = cfg.params.particle.get().resolve(level, ctx.raw());
            if (opts != null) {
                double total = origin.distanceTo(rayEnd);
                double step = Math.max(0.1, cfg.params.spacing.eval(source));
                RayParticles.broadcast(serverLevel, opts, origin, dir, total, step);
            }
        }

        MinecraftServer server = level.getServer();
        if (server != null) {
            CommandSourceStack cmdSrc = source.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            if (cfg.hooks.commandAtHit.isPresent() && anyHit) {
                boolean entityFirst = anyEntityHit && nearestEntityHitDistSq <= blockHitDistSq;
                Vec3 hitPos = entityFirst || blockHit == null ? nearestEntityHit : blockHitPos;
                float off = cfg.hooks.commandHitOffset.isPresent()
                    ? (float) cfg.hooks.commandHitOffset.get().eval(source)
                    : 0.0f;
                if (off != 0) {
                    Vec3 normal = entityFirst || blockHit == null
                        ? dir.scale(-1.0)
                        : faceNormal(blockHit, blockHitFrame);
                    hitPos = hitPos.add(normal.scale(off));
                }
                CommandSourceStack atPos = cmdSrc.withPosition(hitPos);
                server.getCommands().performPrefixedCommand(atPos, StrFill.text(cfg.hooks.commandAtHit.get(), ctx.raw(), ctx.level()));
            }
            if (cfg.hooks.commandAlongRay.isPresent() && (!cfg.hooks.commandAlongRayOnlyOnHit || anyHit)) {
                double total = origin.distanceTo(rayEnd);
                double step = Math.max(0.1, cfg.hooks.commandStep.eval(source));
                for (double t = 0; t < total; t += step) {
                    Vec3 p = origin.add(dir.scale(t));
                    server.getCommands().performPrefixedCommand(cmdSrc.withPosition(p), StrFill.text(cfg.hooks.commandAlongRay.get(), ctx.raw(), ctx.level()));
                }
            }
        }

        if (cfg.chain.isPresent()) {

            Vec3 hitNormal = (blockHit != null && !entityStops && !pierceBlocks)
                ? faceNormal(blockHit, blockHitFrame)
                : null;
            Vec3 chainOrigin = hitNormal != null ? rayEnd.add(hitNormal.scale(0.01)) : rayEnd;
            cast(cfg.chain.get(), ctx, null, chainOrigin, dir, hitNormal, depth + 1);
        }
    }

    private static void outline(ServerLevel level, Cfg cfg, Vec3 origin, Vec3 dir, Vec3 rayEnd, float blockDist,
                                float entityDist, double rx, double ry, double rz, double coneAngle,
                                @Nullable BlockHitResult blockHit, double blockHitDistSq,
                                @Nullable List<BlockPos> piercedBlocks, List<Entity> hitEntities) {
        DevParticles.Ray kind = DevParticles.Ray.ACTION;
        double reach = Math.max(cfg.params.block ? blockDist : 0.0, cfg.params.entity ? entityDist : 0.0);
        DevParticles.ray(level, kind, origin, dir, origin.distanceTo(rayEnd), reach);
        if (cfg.params.entity) {
            double length = cfg.aim.piercesBlocks() ? entityDist : Math.min(entityDist, Math.sqrt(blockHitDistSq));
            DevParticles.detection(level, kind, origin, dir, length, rx, ry, rz, coneAngle);
        }
        if (piercedBlocks != null) {
            for (int i = 0; i < piercedBlocks.size(); i++) DevParticles.mark(level, kind, piercedBlocks.get(i), true);
        } else if (blockHit != null) {
            DevParticles.mark(level, kind, blockHit.getBlockPos(), true);
        }
        for (int i = 0; i < hitEntities.size(); i++) DevParticles.mark(level, kind, hitEntities.get(i), true);
    }

    private static Vec3 faceNormal(BlockHitResult hit, @Nullable SableSubLevels.Frame frame) {
        Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        if (frame == null) return normal;
        Vec3 turned = frame.directionToWorld(normal);
        return turned == null || turned.lengthSqr() < 1.0e-12 ? normal : turned.normalize();
    }

    private static double subLevelCellExitT(SableSubLevels.Frame frame, Vec3 origin, Vec3 dir, BlockPos pos,
                                            double maxT) {
        Vec3 localOrigin = frame.toLocal(origin);
        Vec3 localAhead = frame.toLocal(origin.add(dir));
        if (localOrigin == null || localAhead == null) return maxT;
        return cellExitT(localOrigin, localAhead.subtract(localOrigin), pos, maxT);
    }

    private static double cellExitT(Vec3 origin, Vec3 dir, BlockPos pos, double maxT) {
        double t = maxT;
        t = Math.min(t, axisExitT(origin.x, dir.x, pos.getX()));
        t = Math.min(t, axisExitT(origin.y, dir.y, pos.getY()));
        t = Math.min(t, axisExitT(origin.z, dir.z, pos.getZ()));
        return t;
    }

    private static double axisExitT(double origin, double dir, int cell) {
        if (dir > 1.0e-9) return ((cell + 1) - origin) / dir;
        if (dir < -1.0e-9) return (cell - origin) / dir;
        return Double.POSITIVE_INFINITY;
    }

    private static Vec3 resolveDirection(Cfg cfg, Entity source, @Nullable Vec3 incomingDir, @Nullable Vec3 incomingNormal) {
        if (incomingDir == null) {
            return customOrView(cfg, source, source.getViewVector(1f));
        }
        return switch (cfg.params.chainDirection) {
            case FORWARD -> incomingDir;
            case REFLECT -> incomingNormal != null ? reflect(incomingDir, incomingNormal) : incomingDir;
            case CUSTOM -> customOrView(cfg, source, incomingDir);
        };
    }

    private static Vec3 customOrView(Cfg cfg, Entity source, Vec3 fallback) {
        if (cfg.params.direction.isEmpty()) return fallback;
        Vector v = cfg.params.direction.get();
        return cfg.params.space.toGlobal(source, new Vec3(v.x(), v.y(), v.z()));
    }

    private static Vec3 reflect(Vec3 d, Vec3 n) {
        Vec3 unit = n.normalize();
        return d.subtract(unit.scale(2 * d.dot(unit)));
    }
}
