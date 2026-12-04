package dev.overgrown.apoli.compat.fire;

import it.crystalnest.soul_fire_d.api.FireManager;
import it.crystalnest.soul_fire_d.api.type.FireTyped;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

final class SoulFireTypes {
    private SoulFireTypes() {}

    static String current(Entity entity) {
        ResourceLocation type = ((FireTyped) entity).getFireType();
        return type == null ? FireTypes.DEFAULT : type.toString();
    }

    static void ignite(Entity entity, int seconds, ResourceLocation type) {
        FireManager.setOnFire(entity, seconds, type);
    }
}
