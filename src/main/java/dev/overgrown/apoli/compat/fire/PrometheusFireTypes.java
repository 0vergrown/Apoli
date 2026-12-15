package dev.overgrown.apoli.compat.fire;

import it.crystalnest.prometheus.api.FireManager;
import it.crystalnest.prometheus.api.type.FireTypeSynched;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

final class PrometheusFireTypes {
    private PrometheusFireTypes() {}

    static String current(Entity entity) {
        return entity.getEntityData().get(((FireTypeSynched) entity).fireTypeAccessor());
    }

    static void ignite(Entity entity, float seconds, ResourceLocation type) {
        FireManager.setOnFire(entity, seconds, type);
    }
}
