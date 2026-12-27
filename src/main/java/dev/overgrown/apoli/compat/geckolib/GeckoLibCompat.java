package dev.overgrown.apoli.compat.geckolib;

import dev.overgrown.apoli.Apoli;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.GeoItem;

public final class GeckoLibCompat {
    private static volatile boolean outdated;

    private GeckoLibCompat() {}

    public static void trigger(Entity entity, EquipmentSlot slot, @Nullable String controller,
                               @Nullable String animation, boolean stop) {
        if (outdated) return;
        try {
            triggerItem(entity, slot, controller, animation, stop);
        } catch (LinkageError e) {
            giveUp(e);
        }
    }

    public static void play(Entity body, @Nullable String controller, @Nullable String animation, boolean stop) {
        if (outdated) return;
        try {
            playOnMob(body, controller, animation, stop);
        } catch (LinkageError e) {
            giveUp(e);
        }
    }

    private static void giveUp(LinkageError e) {
        outdated = true;
        Apoli.LOGGER.warn("[Apoli] The installed GeckoLib version is too old for 'apoli:trigger_animation' ({}). "
            + "Animations of GeckoLib mobs and items can't be triggered until it is updated.", e.getMessage());
    }

    private static void playOnMob(Entity body, @Nullable String controller, @Nullable String animation, boolean stop) {
        if (!(body instanceof GeoEntity geo)) return;
        var manager = geo.getAnimatableInstanceCache().getManagerForId(body.getId());
        if (stop) {
            for (String name : manager.getAnimationControllers().keySet()) {
                if (controller == null || controller.equals(name)) manager.stopTriggeredAnimation(name, animation);
            }
        } else if (controller == null) {
            manager.tryTriggerAnimation(animation);
        } else {
            manager.tryTriggerAnimation(controller, animation);
        }
    }

    private static void triggerItem(Entity entity, EquipmentSlot slot, @Nullable String controller,
                                    @Nullable String animation, boolean stop) {
        if (!(entity instanceof LivingEntity living) || !(entity.level() instanceof ServerLevel level)) return;
        ItemStack stack = living.getItemBySlot(slot);
        if (!(stack.getItem() instanceof GeoItem geo)) return;
        long id = GeoItem.getOrAssignId(stack, level);
        if (slot.isArmor()) {
            if (stop) {
                geo.stopTriggeredArmorAnim(entity, id, controller, animation);
            } else {
                geo.triggerArmorAnim(entity, id, controller, animation);
            }
        } else if (stop) {
            geo.stopTriggeredAnim(entity, id, controller, animation);
        } else {
            geo.triggerAnim(entity, id, controller, animation);
        }
    }
}
