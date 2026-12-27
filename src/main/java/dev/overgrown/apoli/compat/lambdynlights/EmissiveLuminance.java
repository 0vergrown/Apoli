package dev.overgrown.apoli.compat.lambdynlights;

import dev.lambdaurora.lambdynlights.api.entity.luminance.EntityLuminance;
import dev.lambdaurora.lambdynlights.api.item.ItemLightSourceManager;
import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.power.builtin.EmissivePower;
import net.minecraft.world.entity.Entity;

public final class EmissiveLuminance implements EntityLuminance {
    public static final EmissiveLuminance INSTANCE = new EmissiveLuminance();
    private static final Type TYPE = Type.registerSimple(Apoli.id("emissive"), INSTANCE);

    private EmissiveLuminance() {}

    @Override
    public Type type() {
        return TYPE;
    }

    @Override
    public int getLuminance(ItemLightSourceManager items, Entity entity) {
        return EmissivePower.castLuminanceOf(entity);
    }
}
