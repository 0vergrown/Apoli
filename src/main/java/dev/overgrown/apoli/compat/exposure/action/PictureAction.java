package dev.overgrown.apoli.compat.exposure.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.overgrown.apoli.action.ActionType;
import dev.overgrown.apoli.action.BiEntityAction;
import dev.overgrown.apoli.action.BlockAction;
import dev.overgrown.apoli.action.EntityAction;
import dev.overgrown.apoli.action.ItemAction;
import dev.overgrown.apoli.codec.LoggedOptionalField;
import dev.overgrown.apoli.compat.exposure.PictureUpdates;
import dev.overgrown.apoli.compat.exposure.Pictures;
import dev.overgrown.apoli.condition.BiEntityCondition;
import dev.overgrown.apoli.condition.BlockCondition;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.condition.context.ItemCtx;
import dev.overgrown.apoli.data.Expression;
import dev.overgrown.apoli.data.ItemSlot;
import dev.overgrown.apoli.data.expr.ExprContext;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class PictureAction implements ActionType<EntityCtx, PictureAction.Cfg> {
    public static final List<String> VARIABLES =
        List.of("picture_x", "picture_y", "picture_z", "picture_age", "picture_subjects");
    public static final Expression UPDATE_DELAY = Expression.constant(5);
    public static final ItemSlot MAINHAND = ItemSlot.parse("weapon.mainhand").result().orElseThrow();

    public enum Place implements StringRepresentable {
        CENTER("center"), CAMERA("camera"), SUBJECT("subject");

        public static final Codec<Place> CODEC = StringRepresentable.fromEnum(Place::values);

        private final String name;

        Place(String name) {
            this.name = name;
        }

        public @Nullable Vec3 in(Frame frame) {
            return switch (this) {
                case CENTER -> Pictures.center(frame).map(center -> Vec3.atCenterOf(center.block())).orElse(null);
                case CAMERA -> Pictures.position(frame).orElse(null);
                case SUBJECT -> Pictures.subjectPosition(frame).orElse(null);
            };
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public record Cfg(ItemSlot slot, Expression index, boolean all, Optional<BiEntityAction> bientityAction, Optional<BiEntityCondition> bientityCondition,
                      Expression limit, Optional<BlockAction> blockAction, Optional<BlockCondition> blockCondition, Place at,
                      Optional<EntityAction> entityAction, Optional<ItemAction> itemAction, Optional<EntityAction> failAction,
                      boolean sameDimension, Update update) {}

    public record Update(boolean image, Expression delay) {
        public static final MapCodec<Update> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("update_image", false).forGetter(Update::image),
            LoggedOptionalField.of("update_delay", Expression.INT_OR_EXPR, UPDATE_DELAY).forGetter(Update::delay)
        ).apply(i, Update::new));

        public void after(Entity holder, MinecraftServer server, Frame frame) {
            if (image) PictureUpdates.update(holder, server, frame, delay.evalInt(holder));
        }
    }

    @Override
    public MapCodec<Cfg> codec() {
        return RecordCodecBuilder.mapCodec(i -> i.group(
            LoggedOptionalField.of("slot", ItemSlot.CODEC, MAINHAND).forGetter(Cfg::slot),
            LoggedOptionalField.of("index", Expression.INT_OR_EXPR, Expression.constant(0)).forGetter(Cfg::index),
            Codec.BOOL.optionalFieldOf("all", false).forGetter(Cfg::all),
            LoggedOptionalField.strict("bientity_action", BiEntityAction.CODEC).forGetter(Cfg::bientityAction),
            LoggedOptionalField.strict("bientity_condition", BiEntityCondition.CODEC).forGetter(Cfg::bientityCondition),
            LoggedOptionalField.of("limit", Expression.INT_OR_EXPR, Expression.constant(0)).forGetter(Cfg::limit),
            LoggedOptionalField.strict("block_action", BlockAction.CODEC).forGetter(Cfg::blockAction),
            LoggedOptionalField.strict("block_condition", BlockCondition.CODEC).forGetter(Cfg::blockCondition),
            LoggedOptionalField.of("at", Place.CODEC, Place.CENTER).forGetter(Cfg::at),
            LoggedOptionalField.strict("entity_action", EntityAction.CODEC).forGetter(Cfg::entityAction),
            LoggedOptionalField.strict("item_action", ItemAction.CODEC).forGetter(Cfg::itemAction),
            LoggedOptionalField.strict("fail_action", EntityAction.CODEC).forGetter(Cfg::failAction),
            Codec.BOOL.optionalFieldOf("same_dimension", false).forGetter(Cfg::sameDimension),
            Update.CODEC.forGetter(Cfg::update)
        ).apply(i, Cfg::new));
    }

    @Override
    public void run(Cfg cfg, EntityCtx ctx) {
        Entity holder = ctx.entity();
        if (holder == null || !(holder.level() instanceof ServerLevel level)) return;
        SlotAccess access = Pictures.slot(holder, cfg.slot());
        Set<Entity> used = new HashSet<>();
        boolean any = false;
        List<Frame> frames = access == SlotAccess.NULL ? List.of()
            : Pictures.frames(access.get(), cfg.all(), cfg.index().evalInt(holder));
        for (Frame frame : frames) {
            if (!use(cfg, holder, level, frame, used)) continue;
            any = true;
            cfg.update().after(holder, level.getServer(), frame);
        }
        if (!any) {
            cfg.failAction().ifPresent(action -> action.run(ctx));
            return;
        }
        cfg.itemAction().ifPresent(action -> runOnItem(action, access, holder));
    }

    private static boolean use(Cfg cfg, Entity holder, ServerLevel level, Frame frame, Set<Entity> used) {
        ServerLevel place = Pictures.level(level.getServer(), frame);
        if (cfg.sameDimension() && place != level) return false;
        List<Entity> subjects = new ArrayList<>();
        int limit = cfg.limit().evalInt(holder);
        for (Entity subject : Pictures.subjects(level.getServer(), frame)) {
            if (limit > 0 && subjects.size() >= limit) break;
            if (cfg.sameDimension() && subject.level() != level || used.contains(subject)) continue;
            BiEntityCtx ctx = new BiEntityCtx(holder, subject, level);
            if (cfg.bientityCondition().isEmpty() || cfg.bientityCondition().get().test(ctx)) subjects.add(subject);
        }
        if (cfg.bientityAction().isPresent() && subjects.isEmpty()) return false;
        Vec3 pos = cfg.at().in(frame);
        BlockCtx block = null;
        if (cfg.blockAction().isPresent() || cfg.blockCondition().isPresent()) {
            if (pos == null || place == null) return false;
            BlockPos at = BlockPos.containing(pos);
            block = new BlockCtx(at, place.getBlockState(at), place, holder);
            if (cfg.blockCondition().isPresent() && !cfg.blockCondition().get().test(block)) return false;
        }
        used.addAll(subjects);
        BlockCtx target = block;
        withVariables(frame, pos == null ? Vec3.ZERO : pos, subjects.size(), () -> {
            for (Entity subject : subjects) {
                cfg.bientityAction().ifPresent(action -> action.run(new BiEntityCtx(holder, subject, level)));
            }
            if (target != null) cfg.blockAction().ifPresent(action -> action.run(target));
            cfg.entityAction().ifPresent(action -> action.run(new EntityCtx(holder, holder.level())));
        });
        return true;
    }

    public static void withVariables(Frame frame, Vec3 pos, int subjects, Runnable body) {
        double[] values = {pos.x, pos.y, pos.z, Pictures.age(frame), subjects};
        double[] previous = new double[values.length];
        for (int k = 0; k < values.length; k++) previous[k] = ExprContext.push(ExprContext.slot(VARIABLES.get(k)), values[k]);
        try {
            body.run();
        } finally {
            for (int k = 0; k < values.length; k++) ExprContext.pop(ExprContext.slot(VARIABLES.get(k)), previous[k]);
        }
    }

    public static void runOnItem(ItemAction action, SlotAccess access, Entity holder) {
        ItemStack stack = access.get();
        LivingEntity living = holder instanceof LivingEntity entity ? entity : null;
        action.run(new ItemCtx(stack, holder.level(), living, access::set));
        if (access.get() == stack && stack.isEmpty()) access.set(ItemStack.EMPTY);
    }
}
