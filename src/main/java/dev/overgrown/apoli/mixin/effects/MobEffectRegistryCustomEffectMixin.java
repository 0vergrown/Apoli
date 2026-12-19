package dev.overgrown.apoli.mixin.effects;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.serialization.Lifecycle;
import dev.overgrown.apoli.effects.CustomMobEffect;
import dev.overgrown.apoli.effects.RuntimeMobEffectRegistry;
import dev.overgrown.apoli.enchantment.DataEnchantment;
import dev.overgrown.apoli.enchantment.RuntimeEnchantmentRegistry;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

@Mixin(MappedRegistry.class)
public abstract class MobEffectRegistryCustomEffectMixin<T> implements RuntimeMobEffectRegistry, RuntimeEnchantmentRegistry {
    @Final
    @Shadow
    private ResourceKey<? extends Registry<T>> key;
    @Final
    @Shadow
    private ObjectList<Holder.Reference<T>> byId;
    @Final
    @Shadow
    private Object2IntMap<T> toId;
    @Final
    @Shadow
    private Map<ResourceLocation, Holder.Reference<T>> byLocation;
    @Final
    @Shadow
    private Map<ResourceKey<T>, Holder.Reference<T>> byKey;
    @Final
    @Shadow
    private Map<T, Holder.Reference<T>> byValue;
    @Final
    @Shadow
    private Map<T, Lifecycle> lifecycles;
    @Shadow
    private int nextId;
    @Shadow
    @Nullable
    private List<Holder.Reference<T>> holdersInOrder;

    @Unique
    private boolean apoli$allowWrite;

    @Unique
    private Map<ResourceKey<T>, Holder.Reference<T>> apoli$retired;

    @WrapMethod(method = "validateWrite()V")
    private void apoli$allowRuntimeWrite(Operation<Void> original) {
        if (this.apoli$allowWrite) return;
        original.call();
    }

    @WrapMethod(method = "validateWrite(Lnet/minecraft/resources/ResourceKey;)V")
    private void apoli$allowRuntimeWriteKey(ResourceKey<T> resourceKey, Operation<Void> original) {
        if (this.apoli$allowWrite) return;
        original.call(resourceKey);
    }

    @Override
    public void apoli$unregisterCustom(Set<ResourceLocation> keep) {
        if (!this.key.equals(Registries.MOB_EFFECT)) return;
        apoli$unregister(value -> value instanceof CustomMobEffect effect && !keep.contains(effect.id));
    }

    @Override
    public void apoli$unregisterData(Set<ResourceLocation> keep) {
        if (!this.key.equals(Registries.ENCHANTMENT)) return;
        apoli$unregister(value -> value instanceof DataEnchantment enchantment && !keep.contains(enchantment.id));
    }

    @Unique
    private void apoli$unregister(Predicate<Object> retires) {
        Iterator<Map.Entry<ResourceKey<T>, Holder.Reference<T>>> keys = this.byKey.entrySet().iterator();
        while (keys.hasNext()) {
            Map.Entry<ResourceKey<T>, Holder.Reference<T>> entry = keys.next();
            if (!apoli$retires(entry.getValue(), retires)) continue;
            ResourceKey<T> retiredKey = entry.getKey();
            Holder.Reference<T> retiredReference = entry.getValue();
            keys.remove();
            if (this.apoli$retired == null) this.apoli$retired = new HashMap<>();
            this.apoli$retired.put(retiredKey, retiredReference);
        }

        Iterator<Holder.Reference<T>> locations = this.byLocation.values().iterator();
        while (locations.hasNext()) {
            if (apoli$retires(locations.next(), retires)) locations.remove();
        }

        this.byValue.keySet().removeIf(retires);
        this.toId.keySet().removeIf(retires);
        this.lifecycles.keySet().removeIf(retires);

        this.holdersInOrder = null;

        int first = -1;
        for (int i = 0; i < this.byId.size(); i++) {
            if (apoli$retires(this.byId.get(i), retires)) {
                first = i;
                break;
            }
        }
        if (first < 0) return;

        int write = first;
        for (int read = first; read < this.byId.size(); read++) {
            Holder.Reference<T> reference = this.byId.get(read);
            if (reference == null || apoli$retires(reference, retires)) continue;
            this.byId.set(write, reference);
            this.toId.put(reference.value(), write);
            write++;
        }
        this.byId.size(write);
        this.nextId = write;
    }

    @Override
    @SuppressWarnings("unchecked")
    public CustomMobEffect apoli$register(CustomMobEffect effect) {
        if (!this.key.equals(Registries.MOB_EFFECT)) return effect;

        ResourceKey<T> resourceKey = ResourceKey.create(this.key, effect.id);
        CustomMobEffect installed = effect;
        if (this.apoli$retired != null) {
            Holder.Reference<T> previous = this.apoli$retired.remove(resourceKey);
            if (previous != null) {
                this.byKey.put(resourceKey, previous);
                if (previous.isBound() && previous.value() instanceof CustomMobEffect earlier) {
                    earlier.copyFrom(effect);
                    installed = earlier;
                }
            }
        }

        this.apoli$allowWrite = true;
        try {
            Registry.register((Registry<T>) (Object) this, resourceKey, (T) installed);
        } finally {
            this.apoli$allowWrite = false;
        }
        return installed;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean apoli$placeAt(CustomMobEffect effect, int id) {
        if (!this.key.equals(Registries.MOB_EFFECT)) return false;
        return apoli$swapTo((T) effect, id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public DataEnchantment apoli$registerData(DataEnchantment enchantment) {
        if (!this.key.equals(Registries.ENCHANTMENT)) return enchantment;

        ResourceKey<T> resourceKey = ResourceKey.create(this.key, enchantment.id);
        DataEnchantment installed = enchantment;
        if (this.apoli$retired != null) {
            Holder.Reference<T> previous = this.apoli$retired.remove(resourceKey);
            if (previous != null) {
                this.byKey.put(resourceKey, previous);
                if (previous.isBound() && previous.value() instanceof DataEnchantment earlier) installed = earlier;
            }
        }

        this.apoli$allowWrite = true;
        try {
            Registry.register((Registry<T>) (Object) this, resourceKey, (T) installed);
        } finally {
            this.apoli$allowWrite = false;
        }
        return installed;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean apoli$placeDataAt(DataEnchantment enchantment, int id) {
        if (!this.key.equals(Registries.ENCHANTMENT)) return false;
        return apoli$swapTo((T) enchantment, id);
    }

    @Unique
    private boolean apoli$swapTo(T value, int id) {
        int current = this.toId.getInt(value);
        if (current < 0 || id < 0 || id >= this.byId.size()) return false;
        if (current == id) return true;
        Holder.Reference<T> moving = this.byId.get(current);
        Holder.Reference<T> displaced = this.byId.get(id);
        this.byId.set(id, moving);
        this.byId.set(current, displaced);
        this.toId.put(value, id);
        if (displaced != null && displaced.isBound()) this.toId.put(displaced.value(), current);
        this.holdersInOrder = null;
        return true;
    }

    @Unique
    private static boolean apoli$retires(Holder.Reference<?> reference, Predicate<Object> retires) {
        return reference != null && reference.isBound() && retires.test(reference.value());
    }
}
