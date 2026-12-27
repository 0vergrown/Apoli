package dev.overgrown.apoli.compat.lambdynlights;

import dev.lambdaurora.lambdynlights.api.DynamicLightsContext;
import dev.lambdaurora.lambdynlights.api.DynamicLightsInitializer;
import dev.lambdaurora.lambdynlights.api.entity.EntityLightSource;
import dev.lambdaurora.lambdynlights.api.item.ItemLightSourceManager;
import dev.overgrown.apoli.client.light.EntityLights;

import java.util.List;

public final class ApoliDynamicLights implements DynamicLightsInitializer {

    @Override
    public void onInitializeDynamicLights(DynamicLightsContext context) {
        EntityLightSource emissive = new EntityLightSource(
            EntityLightSource.EntityPredicate.builder().build(), List.of(EmissiveLuminance.INSTANCE));
        context.entityLightSourceManager().onRegisterEvent().register(sources -> sources.register(emissive));
        EntityLights.handOver();
    }

    @Override
    @SuppressWarnings("removal")
    public void onInitializeDynamicLights(ItemLightSourceManager items) {}
}
