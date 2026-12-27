package dev.overgrown.apoli.entity.sleep;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

public enum SleepingBody {
    BACK,
    SIDE,
    STILL;

    private static final float UPRIGHT = 2.3F;
    private static final float FLAT = 0.8F;
    private static final float EYE_HEIGHT = 0.2F;
    private static final float SIDE_BY_WIDTH = 0.4F;
    private static final float SIDE_BY_HEIGHT = 0.3F;

    public static SleepingBody of(LivingEntity entity) {
        if (entity instanceof Player) return BACK;
        EntityDimensions standing = entity.getDimensions(Pose.STANDING);
        float shape = standing.height() / standing.width();
        if (shape >= UPRIGHT) return BACK;
        return shape >= FLAT ? SIDE : STILL;
    }

    public static float lyingHeight(EntityDimensions standing) {
        return Math.min(standing.width() * SIDE_BY_WIDTH, standing.height() * SIDE_BY_HEIGHT);
    }

    public static EntityDimensions hitbox(LivingEntity entity) {
        EntityDimensions standing = entity.getDimensions(Pose.STANDING);
        return EntityDimensions.fixed(standing.width(), Math.min(standing.width(), standing.height()))
            .withEyeHeight(EYE_HEIGHT);
    }
}
