package dev.overgrown.apoli.compat.exposure.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.entity.TeleportHelper;
import dev.overgrown.apoli.power.builtin.PreventTeleportHandler;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class TeleportToPictureAction implements ActionType<EntityCtx, TeleportToPictureAction.Cfg> {
    private static final int SAFE_RANGE = 3;

    public enum To implements StringRepresentable {
        CENTER("center"), CAMERA("camera"), SUBJECT("subject"), CURRENT_SUBJECT("current_subject");

        public static final Codec<To> CODEC = StringRepresentable.fromEnum(To::values);

        private final String name;

        To(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Cfg(ItemSlot slot, Expression index, To to, boolean turn, boolean safe, Optional<Expression> maxDistance,
                      Optional<EntityAction> beforeAction, Optional<ItemAction> itemAction,
                      Optional<EntityAction> successAction, Optional<EntityAction> failAction) {}

    private record Goal(ServerLevel level, Vec3 pos) {}

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("slot", ItemSlot.CODEC, PictureAction.MAINHAND).forGetter(Cfg::slot),
            LoggedOptionalField.of("index", Expression.INT_OR_EXPR, Expression.constant(0)).forGetter(Cfg::index),
            LoggedOptionalField.of("to", To.CODEC, To.CENTER).forGetter(Cfg::to),
            Codec.BOOL.optionalFieldOf("turn", true).forGetter(Cfg::turn),
            Codec.BOOL.optionalFieldOf("safe", true).forGetter(Cfg::safe),
            LoggedOptionalField.strict("max_distance", Expression.DOUBLE_OR_EXPR).forGetter(Cfg::maxDistance),
            LoggedOptionalField.strict("before_action", EntityAction.CODEC).forGetter(Cfg::beforeAction),
            LoggedOptionalField.strict("item_action", ItemAction.CODEC).forGetter(Cfg::itemAction),
            LoggedOptionalField.strict("success_action", EntityAction.CODEC).forGetter(Cfg::successAction),
            LoggedOptionalField.strict("fail_action", EntityAction.CODEC).forGetter(Cfg::failAction)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity holder = ctx.entity();
        if (holder == null || !(holder.level() instanceof ServerLevel level)) return;
        SlotAccess access = Pictures.slot(holder, cfg.slot());
        Frame frame = access == SlotAccess.NULL ? null : Pictures.frame(access.get(), cfg.index().evalInt(holder));
        Entity moved = frame == null ? null : teleport(cfg, ctx, holder, level, frame);
        if (moved == null) {
            cfg.failAction().ifPresent(action -> action.run(ctx));
            return;
        }
        if (moved.isRemoved()) return;
        int subjects = Pictures.subjects(level.getServer(), frame).size();
        PictureAction.withVariables(frame, moved.position(), subjects, () -> {
            SlotAccess held = moved == holder ? access : Pictures.slot(moved, cfg.slot());
            cfg.itemAction().ifPresent(action -> PictureAction.runOnItem(action, held, moved));
            cfg.successAction().ifPresent(action -> action.run(new EntityCtx(moved, moved.level())));
        });
    }

    private static @Nullable Entity teleport(Cfg cfg, EntityCtx ctx, Entity holder, ServerLevel level, Frame frame) {
        Goal goal = goal(cfg, holder, level, frame);
        if (goal == null) return null;
        if (cfg.maxDistance().isPresent()) {
            double max = cfg.maxDistance().get().eval(holder);
            if (goal.level() != level || holder.position().distanceToSqr(goal.pos()) > max * max) return null;
        }
        Vec3 pos = goal.pos();
        if (cfg.safe()) {
            pos = safe(holder, goal);
            if (pos == null) return null;
        }
        float yaw = cfg.turn() ? Pictures.yaw(frame) : holder.getYRot();
        float pitch = cfg.turn() ? Pictures.pitch(frame) : holder.getXRot();
        if (cfg.beforeAction().isPresent()) {
            if (PreventTeleportHandler.prevented(holder, goal.level() != level)) return null;
            int subjects = Pictures.subjects(level.getServer(), frame).size();
            PictureAction.withVariables(frame, pos, subjects, () -> cfg.beforeAction().get().run(ctx));
            if (holder.isRemoved()) return holder;
        }
        return TeleportHelper.teleport(holder, goal.level(), pos.x, pos.y, pos.z, yaw, pitch);
    }

    private static @Nullable Goal goal(Cfg cfg, Entity holder, ServerLevel level, Frame frame) {
        if (cfg.to() == To.CURRENT_SUBJECT) {
            List<Entity> subjects = Pictures.subjects(level.getServer(), frame);
            for (Entity subject : subjects) {
                if (subject != holder && subject.level() instanceof ServerLevel place) return new Goal(place, subject.position());
            }
            return null;
        }
        ServerLevel place = Pictures.level(level.getServer(), frame);
        if (place == null) return null;
        Vec3 pos = switch (cfg.to()) {
            case CAMERA -> Pictures.position(frame).orElse(null);
            case SUBJECT -> Pictures.subjectPosition(frame).orElse(null);
            default -> Pictures.center(frame).map(center -> Vec3.atBottomCenterOf(center.beside())).orElse(null);
        };
        return pos == null ? null : new Goal(place, pos);
    }

    private static @Nullable Vec3 safe(Entity holder, Goal goal) {
        if (fits(holder, goal.level(), goal.pos())) return goal.pos();
        BlockPos origin = BlockPos.containing(goal.pos());
        Vec3 best = null;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-SAFE_RANGE, -SAFE_RANGE, -SAFE_RANGE),
            origin.offset(SAFE_RANGE, SAFE_RANGE, SAFE_RANGE))) {
            Vec3 spot = Vec3.atBottomCenterOf(pos);
            if (best != null && spot.distanceToSqr(goal.pos()) >= best.distanceToSqr(goal.pos())) continue;
            if (fits(holder, goal.level(), spot)) best = spot;
        }
        return best;
    }

    private static boolean fits(Entity holder, ServerLevel level, Vec3 pos) {
        AABB box = holder.getBoundingBox().move(pos.subtract(holder.position()));
        if (!level.noCollision(box.deflate(1.0E-4)) || level.containsAnyLiquid(box)) return false;
        return !level.noCollision(box.move(0.0, -0.6, 0.0));
    }
}
