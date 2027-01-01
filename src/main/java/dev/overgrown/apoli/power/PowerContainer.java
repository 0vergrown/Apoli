package dev.overgrown.apoli.power;

import dev.overgrown.apoli.PowerContainerAttachment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;

public interface PowerContainer {
    boolean addPower(ResourceLocation power, ResourceLocation source);

    boolean removePower(ResourceLocation power, ResourceLocation source);

    boolean removeAllFromSource(ResourceLocation source);

    boolean removePowerCompletely(ResourceLocation power);

    void clear();

    boolean hasPower(ResourceLocation power);

    default boolean isEmpty() {
        return allPowers().isEmpty();
    }

    default List<ResourceLocation> powersOfType(ResourceLocation canonicalTypeId) {
        List<ResourceLocation> out = null;
        for (ResourceLocation powerId : allPowers()) {
            Power power = ApoliPowers.get(powerId);
            if (power == null) continue;
            if (!canonicalTypeId.equals(PowerTypeRegistry.resolveId(power.typeId()))) continue;
            if (out == null) out = new ArrayList<>(2);
            out.add(powerId);
        }
        return out == null ? List.of() : out;
    }

    Set<ResourceLocation> sourcesOf(ResourceLocation power);

    Set<ResourceLocation> allPowers();

    default int powerCount() {
        return allPowers().size();
    }

    Set<ResourceLocation> allSources();

    boolean suppressPower(ResourceLocation power, ResourceLocation source);

    boolean unsuppressPower(ResourceLocation power, ResourceLocation source);

    default boolean suppressAll(Collection<ResourceLocation> powers, ResourceLocation source) {
        boolean any = false;
        for (ResourceLocation power : powers) {
            if (suppressPower(power, source)) any = true;
        }
        return any;
    }

    default boolean unsuppressAll(Collection<ResourceLocation> powers, ResourceLocation source) {
        boolean any = false;
        for (ResourceLocation power : powers) {
            if (unsuppressPower(power, source)) any = true;
        }
        return any;
    }

    default boolean unsuppressAllFromSource(ResourceLocation source) {
        return unsuppressAll(List.copyOf(directlySuppressedPowers()), source);
    }

    boolean isSuppressed(ResourceLocation power);

    Set<ResourceLocation> suppressedPowers();

    default Set<ResourceLocation> directlySuppressedPowers() {
        return suppressedPowers();
    }

    Set<ResourceLocation> suppressionSourcesOf(ResourceLocation power);

    LivingEntity owner();

    Entity rawOwner();

    void markDirty();

    double getAuxDoubleOr(ResourceLocation powerId, double fallback);

    default OptionalDouble getAuxDouble(ResourceLocation powerId) {
        double value = getAuxDoubleOr(powerId, Double.NaN);
        return Double.isNaN(value) ? OptionalDouble.empty() : OptionalDouble.of(value);
    }

    default boolean hasAux(ResourceLocation powerId) {
        return !Double.isNaN(getAuxDoubleOr(powerId, Double.NaN));
    }

    default OptionalInt getAuxInt(ResourceLocation powerId) {
        double value = getAuxDoubleOr(powerId, Double.NaN);
        return Double.isNaN(value) ? OptionalInt.empty() : OptionalInt.of((int) Math.floor(value));
    }

    default int getAuxIntOr(ResourceLocation powerId, int fallback) {
        double value = getAuxDoubleOr(powerId, Double.NaN);
        return Double.isNaN(value) ? fallback : (int) Math.floor(value);
    }

    default double @Nullable [] getAuxDoubles(ResourceLocation powerId) {
        return null;
    }

    static @Nullable PowerContainer of(Entity entity) {
        return PowerContainerAttachment.get(entity);
    }
}
