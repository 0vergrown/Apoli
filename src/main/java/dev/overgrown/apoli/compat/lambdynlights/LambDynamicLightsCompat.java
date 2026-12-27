package dev.overgrown.apoli.compat.lambdynlights;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.client.light.EntityLights;
import dev.overgrown.apoli.power.builtin.EmissivePower;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

public final class LambDynamicLightsCompat {

    private static final String LIGHT_SOURCES = "dev/lambdaurora/lambdynlights/api/entity/EntityLightSourceManager.class";
    private static final String HANDLER = "dev.lambdaurora.lambdynlights.api.DynamicLightHandler";
    private static final String HANDLERS = "dev.lambdaurora.lambdynlights.api.DynamicLightHandlers";

    private LambDynamicLightsCompat() {}

    public static void init() {
        ClassLoader loader = LambDynamicLightsCompat.class.getClassLoader();
        if (loader.getResource(LIGHT_SOURCES) != null) return;
        try {
            Class<?> handlerClass = Class.forName(HANDLER, false, loader);
            Class<?> handlersClass = Class.forName(HANDLERS, false, loader);
            Method register = handlersClass.getMethod("registerDynamicLightHandler", EntityType.class, handlerClass);
            Object handler = Proxy.newProxyInstance(loader, new Class<?>[]{handlerClass}, new Bridge());
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                register.invoke(null, type, handler);
            }
            EntityLights.handOver();
        } catch (ReflectiveOperationException e) {
            Apoli.LOGGER.warn("[Apoli] This version of LambDynamicLights is not supported, so Apoli lights the area around"
                + " apoli:emissive entities by itself", e);
        }
    }

    private static final class Bridge implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            return switch (method.getName()) {
                case "getLuminance" -> EmissivePower.castLuminanceOf((Entity) args[0]);
                case "isWaterSensitive" -> false;
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                case "toString" -> "ApoliEmissiveDynamicLightHandler";
                default -> throw new UnsupportedOperationException(method.getName());
            };
        }
    }
}
