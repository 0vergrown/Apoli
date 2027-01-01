package dev.overgrown.apoli.client.render;

import dev.overgrown.apoli.client.disguise.ClientDisguiseManager;
import dev.overgrown.apoli.power.builtin.InvisibilityPower;
import dev.overgrown.apoli.power.builtin.SeeInvisiblePower;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class BodyVisibility {
    public static final float SEE_THROUGH = 0.15F;

    private BodyVisibility() {}

    public static boolean hiddenFromViewer(LivingEntity entity) {
        if (!InvisibilityPower.inUse()) return false;
        Player viewer = Minecraft.getInstance().player;
        return viewer != null && ClientDisguiseManager.powerSource(entity).isInvisibleTo(viewer);
    }

    public static float alpha(Entity entity) {
        boolean invisible = entity.isInvisible();
        if (!invisible && !InvisibilityPower.inUse()) return 1.0F;
        Player viewer = Minecraft.getInstance().player;
        if (viewer == null) return invisible ? 0.0F : 1.0F;
        if (entity.isInvisibleTo(viewer)) return 0.0F;
        if (!invisible) return 1.0F;
        float opacity = SeeInvisiblePower.revealOpacity(viewer, entity);
        return Float.isNaN(opacity) ? SEE_THROUGH : 1.0F - opacity;
    }
}
