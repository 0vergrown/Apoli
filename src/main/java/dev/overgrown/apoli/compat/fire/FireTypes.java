package dev.overgrown.apoli.compat.fire;

import dev.overgrown.apoli.compat.ModCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public final class FireTypes {
    public static final ResourceLocation FIRE = ResourceLocation.withDefaultNamespace("fire");
    static final String DEFAULT = "minecraft:";

    private FireTypes() {}

    public static String key(ResourceLocation type) {
        return type.equals(FIRE) ? DEFAULT : type.toString();
    }

    public static String current(Entity entity) {
        return ModCompat.PROMETHEUS ? PrometheusFireTypes.current(entity) : DEFAULT;
    }

    public static void ignite(Entity entity, float seconds, @Nullable ResourceLocation type) {
        if (type != null && ModCompat.PROMETHEUS && !entity.level().isClientSide()) {
            PrometheusFireTypes.ignite(entity, seconds, type);
        } else {
            entity.igniteForSeconds(seconds);
        }
    }
}
