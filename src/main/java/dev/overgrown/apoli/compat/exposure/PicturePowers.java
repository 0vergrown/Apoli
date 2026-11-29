package dev.overgrown.apoli.compat.exposure;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.action.ActionTypes;
import dev.overgrown.apoli.compat.exposure.action.PictureAction;
import dev.overgrown.apoli.compat.exposure.action.TakePictureAction;
import dev.overgrown.apoli.compat.exposure.action.TeleportToPictureAction;
import dev.overgrown.apoli.compat.exposure.action.UpdatePictureAction;
import dev.overgrown.apoli.compat.exposure.condition.PictureCondition;
import dev.overgrown.apoli.compat.exposure.condition.PicturedCondition;
import dev.overgrown.apoli.condition.ConditionTypes;
import dev.overgrown.apoli.condition.context.BiEntityCtx;
import dev.overgrown.apoli.condition.context.BlockCtx;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.expr.ExprVars;
import dev.overgrown.apoli.power.PowerLookup;
import dev.overgrown.apoli.power.PowerTypeRegistry;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public final class PicturePowers {
    public static final ResourceLocation ACTION_ON_PICTURE = Apoli.id("action_on_picture");
    public static final ResourceLocation ACTION_WHEN_PICTURED = Apoli.id("action_when_pictured");
    public static final ResourceLocation PREVENT_PICTURE = Apoli.id("prevent_picture");

    private PicturePowers() {}

    public static void registerPowers() {
        PowerTypeRegistry.register(ACTION_ON_PICTURE, new PicturePowerType<>(PictureConfigs.OnPicture.CODEC));
        PowerTypeRegistry.register(ACTION_WHEN_PICTURED, new PicturePowerType<>(PictureConfigs.WhenPictured.CODEC));
        PowerTypeRegistry.register(PictureClickPower.CANONICAL, new PictureClickPower());
        PowerTypeRegistry.register(PREVENT_PICTURE, new PicturePowerType<>(PictureConfigs.Prevent.CODEC));
    }

    public static void registerActions() {
        for (String variable : PictureAction.VARIABLES) ExprVars.registerContext(variable);
        ExprVars.registerContext(TakePictureAction.INDEX);
        ActionTypes.ENTITY.register(Apoli.id("take_picture"), new TakePictureAction());
        ActionTypes.ENTITY.register(Apoli.id("picture_action"), new PictureAction());
        ActionTypes.ENTITY.register(Apoli.id("teleport_to_picture"), new TeleportToPictureAction());
    }

    public static void registerItemActions() {
        ActionTypes.ITEM.register(Apoli.id("update_picture"), new UpdatePictureAction());
    }

    public static void registerItemConditions() {
        ConditionTypes.ITEM.register(Apoli.id("picture"), new PictureCondition());
    }

    public static void registerBiEntityConditions() {
        ConditionTypes.BI_ENTITY.register(Apoli.id("pictured"), new PicturedCondition());
    }

    public static boolean prevents(@Nullable Entity subject, @Nullable Entity photographer,
                                   Predicate<PictureConfigs.Prevent> what) {
        if (subject == null || !PowerLookup.holdsType(subject, PREVENT_PICTURE)) return false;
        return PowerLookup.anyActive(subject, PREVENT_PICTURE, PictureConfigs.Prevent.class, cfg -> what.test(cfg)
            && (cfg.bientityCondition().isEmpty() || photographer != null
                && cfg.bientityCondition().get().test(new BiEntityCtx(photographer, subject, subject.level()))));
    }

    public static void onPicture(@Nullable Entity photographer, List<? extends Entity> subjects, Frame frame) {
        if (photographer != null && photographer.level() instanceof ServerLevel level
            && PowerLookup.holdsType(photographer, ACTION_ON_PICTURE)) {
            PowerLookup.forEach(photographer, ACTION_ON_PICTURE, PictureConfigs.OnPicture.class,
                cfg -> taken(cfg, photographer, level, subjects, frame));
        }
        for (Entity subject : subjects) {
            if (subject.isRemoved() || !PowerLookup.holdsType(subject, ACTION_WHEN_PICTURED)) continue;
            PowerLookup.forEach(subject, ACTION_WHEN_PICTURED, PictureConfigs.WhenPictured.class,
                cfg -> pictured(cfg, photographer, subject));
        }
    }

    private static void taken(PictureConfigs.OnPicture cfg, Entity photographer, ServerLevel level,
                              List<? extends Entity> subjects, Frame frame) {
        if (cfg.selfie().isPresent() && cfg.selfie().get() != Pictures.selfie(frame)) return;
        if (cfg.flash().isPresent() && cfg.flash().get() != Pictures.flash(frame)) return;
        for (Entity subject : subjects) {
            BiEntityCtx ctx = new BiEntityCtx(photographer, subject, level);
            if (cfg.bientityCondition().isPresent() && !cfg.bientityCondition().get().test(ctx)) continue;
            cfg.bientityAction().ifPresent(action -> action.run(ctx));
        }
        cfg.entityAction().ifPresent(action -> action.run(new EntityCtx(photographer, level)));
        if (cfg.blockAction().isEmpty()) return;
        ServerLevel place = Pictures.level(level.getServer(), frame);
        if (place == null) return;
        Pictures.center(frame).ifPresent(center -> {
            BlockPos pos = center.block();
            cfg.blockAction().get().run(new BlockCtx(pos, place.getBlockState(pos), place, photographer));
        });
    }

    private static void pictured(PictureConfigs.WhenPictured cfg, @Nullable Entity photographer, Entity subject) {
        BiEntityCtx ctx = photographer == null ? null : new BiEntityCtx(photographer, subject, subject.level());
        if (cfg.bientityCondition().isPresent() && (ctx == null || !cfg.bientityCondition().get().test(ctx))) return;
        if (ctx != null) cfg.bientityAction().ifPresent(action -> action.run(ctx));
        cfg.entityAction().ifPresent(action -> action.run(new EntityCtx(subject, subject.level())));
    }
}
