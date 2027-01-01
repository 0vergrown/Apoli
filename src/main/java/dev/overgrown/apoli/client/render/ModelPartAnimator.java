package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.data.ModelPartTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ModelPartAnimator {
    private ModelPartAnimator() {}

    private static final ModelPartTimeline TIMELINE = new ModelPartTimeline(ModelPartTimeline.DRAWN);

    public static List<ModelPartTimeline.Slot> update(@Nullable LivingEntity entity) {
        if (entity == null) return List.of();
        return TIMELINE.update(entity, now(entity));
    }

    public static int attachments(@Nullable LivingEntity entity) {
        if (entity == null) return 0;
        return TIMELINE.attachments(entity, now(entity));
    }

    public static boolean overridesPose(@Nullable LivingEntity entity) {
        if (entity == null) return false;
        return TIMELINE.overridesPose(entity, now(entity));
    }

    public static float ageInTicks(@Nullable Entity entity) {
        return entity == null ? 0.0F : (float) now(entity);
    }

    public static ModelPartTimeline timeline() {
        return TIMELINE;
    }

    public static void follow(int unseen) {
        TIMELINE.follow(unseen);
    }

    public static void forget(LivingEntity entity) {
        TIMELINE.forget(entity);
    }

    public static void skip(LivingEntity entity, int ticks) {
        TIMELINE.skip(entity, ticks);
    }

    public static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    }

    public static float partialTick(Entity entity) {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(!entity.level().tickRateManager().isEntityFrozen(entity));
    }

    public static double now(Entity entity) {
        return entity.tickCount + (double) partialTick(entity);
    }
}
