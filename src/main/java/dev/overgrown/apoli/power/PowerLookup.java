package dev.overgrown.apoli.power;

import dev.overgrown.apoli.attribution.PowerCause;
import dev.overgrown.apoli.client.ClientResolvedPowers;
import dev.overgrown.apoli.condition.context.EntityCtx;
import dev.overgrown.apoli.data.AttributeModifier;
import dev.overgrown.apoli.data.AttributeModifierHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

public final class PowerLookup {
    private PowerLookup() {}

    public static boolean holdsType(@Nullable Entity entity, ResourceLocation canonicalId) {
        if (entity == null) return false;
        PowerContainer container = PowerContainer.of(entity);
        return container != null && !container.isEmpty() && !container.powersOfType(canonicalId).isEmpty();
    }

    public static @Nullable ResourceLocation idOf(@Nullable Entity entity, ResourceLocation canonicalId, Object config) {
        PowerContainer container = entity == null ? null : PowerContainer.of(entity);
        if (container == null) return null;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        for (int i = 0; i < powers.size(); i++) {
            Power power = ApoliPowers.get(powers.get(i));
            if (power != null && power.config() == config) return powers.get(i);
        }
        return null;
    }

    public static boolean conditionHolds(Entity entity, ResourceLocation powerId) {
        Power power = ApoliPowers.get(powerId);
        return power == null || power.condition().isEmpty()
            || power.condition().get().test(EntityCtx.of(entity, entity.level()));
    }

    public static boolean hasActive(@Nullable Entity entity, ResourceLocation canonicalId) {
        if (entity == null) return false;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return false;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return false;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    @Nullable
    public static <C> C firstActive(@Nullable Entity entity, ResourceLocation canonicalId, Class<C> configClass) {
        if (entity == null) return null;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return null;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return null;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            Object cfg = power.config();
            if (!configClass.isInstance(cfg)) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            return (C) cfg;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static <C> void forEachEntry(@Nullable Entity entity, ResourceLocation canonicalId,
                                        Class<C> configClass, BiConsumer<ResourceLocation, C> consumer) {
        if (entity == null) return;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            Object cfg = power.config();
            if (!configClass.isInstance(cfg)) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            boolean attributed = PowerCause.push(entity, powerId);
            try {
                consumer.accept(powerId, (C) cfg);
            } finally {
                if (attributed) PowerCause.pop();
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static <C> void forEach(@Nullable Entity entity, ResourceLocation canonicalId,
                                   Class<C> configClass, Consumer<C> consumer) {
        if (entity == null) return;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            Object cfg = power.config();
            if (!configClass.isInstance(cfg)) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            boolean attributed = PowerCause.push(entity, powerId);
            try {
                consumer.accept((C) cfg);
            } finally {
                if (attributed) PowerCause.pop();
            }
        }
    }

    public static <C> boolean anyActive(@Nullable Entity entity, ResourceLocation canonicalId, Class<C> configClass,
                                        java.util.function.Predicate<C> test) {
        return anyActive(entity, canonicalId, configClass, PowerLookup::testConfig, test);
    }

    private static <C> boolean testConfig(C config, java.util.function.Predicate<C> test) {
        return test.test(config);
    }

    @SuppressWarnings("unchecked")
    public static <C, A> boolean anyActive(@Nullable Entity entity, ResourceLocation canonicalId, Class<C> configClass,
                                           BiPredicate<C, A> test, A argument) {
        if (entity == null) return false;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return false;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return false;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            Object cfg = power.config();
            if (!configClass.isInstance(cfg) || !test.test((C) cfg, argument)) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public static <C> void collect(@Nullable Entity entity, ResourceLocation canonicalId, Class<C> configClass,
                                   List<C> out) {
        if (entity == null) return;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            Object cfg = power.config();
            if (!configClass.isInstance(cfg)) continue;
            if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            out.add((C) cfg);
        }
    }

    public static <C> List<C> active(@Nullable Entity entity, ResourceLocation canonicalId,
                                     Class<C> configClass) {
        List<C>[] result = new List[]{List.of()};
        forEach(entity, canonicalId, configClass, c -> {
            if (result[0] == List.<C>of()) result[0] = new ArrayList<>();
            result[0].add(c);
        });
        return result[0];
    }

    private static boolean resolvedLocally(Entity entity) {
        return entity.level().isClientSide() && entity instanceof Player player && player.isLocalPlayer();
    }

    @SuppressWarnings("unchecked")
    public static <C> void forEachResolved(@Nullable Entity entity, ResourceLocation canonicalId,
                                           Class<C> configClass, Consumer<C> consumer) {
        if (entity == null) return;
        if (!resolvedLocally(entity)) {
            forEach(entity, canonicalId, configClass, consumer);
            return;
        }
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId) || !ClientResolvedPowers.isActive(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power != null && configClass.isInstance(power.config())) consumer.accept((C) power.config());
        }
    }

    @SuppressWarnings("unchecked")
    public static <C, A> double modifyResolved(@Nullable Entity entity, ResourceLocation canonicalId, Class<C> configClass,
                                               Function<C, List<AttributeModifier>> modifiers, BiPredicate<C, A> applies,
                                               A argument, double value) {
        if (entity == null) return value;
        PowerContainer container = PowerContainer.of(entity);
        if (container == null || container.isEmpty()) return value;
        List<ResourceLocation> powers = container.powersOfType(canonicalId);
        if (powers.isEmpty()) return value;
        boolean resolved = resolvedLocally(entity);
        List<AttributeModifier> found = null;
        boolean merged = false;
        EntityCtx ctx = null;
        for (int i = 0; i < powers.size(); i++) {
            ResourceLocation powerId = powers.get(i);
            if (container.isSuppressed(powerId)) continue;
            Power power = ApoliPowers.get(powerId);
            if (power == null || !configClass.isInstance(power.config())) continue;
            C cfg = (C) power.config();
            List<AttributeModifier> own = modifiers.apply(cfg);
            if (own.isEmpty() || !applies.test(cfg, argument)) continue;
            if (resolved) {
                if (!ClientResolvedPowers.isActive(powerId)) continue;
            } else if (power.condition().isPresent()) {
                if (ctx == null) ctx = EntityCtx.of(entity, entity.level());
                if (!power.condition().get().test(ctx)) continue;
            }
            if (found == null) {
                found = own;
                continue;
            }
            if (!merged) {
                found = new ArrayList<>(found);
                merged = true;
            }
            found.addAll(own);
        }
        if (found == null) return value;
        return AttributeModifierHelper.apply(value, merged ? AttributeModifierHelper.ensureSorted(found) : found, entity);
    }
}
