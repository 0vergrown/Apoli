package dev.overgrown.apoli.compat.forge.mixin;

import dev.overgrown.apoli.compat.forge.ForgeRegistryTable;
import dev.overgrown.apoli.compat.forge.ForgeRegistryWrapper;
import dev.overgrown.apoli.effects.CustomMobEffect;
import dev.overgrown.apoli.effects.RuntimeMobEffectRegistry;
import dev.overgrown.apoli.enchantment.DataEnchantment;
import dev.overgrown.apoli.enchantment.RuntimeEnchantmentRegistry;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

@Mixin(targets = "net.minecraftforge.registries.NamespacedWrapper", remap = false)
public abstract class NamespacedWrapperMixin<T> implements RuntimeMobEffectRegistry, RuntimeEnchantmentRegistry, ForgeRegistryWrapper {
    @Shadow
    private List<Holder.Reference<T>> holdersSorted;
    @Shadow
    private ObjectList<Holder.Reference<T>> holdersById;
    @Shadow
    private Map<ResourceLocation, Holder.Reference<T>> holdersByName;
    @Shadow
    private Map<T, Holder.Reference<T>> holders;

    @Unique
    private ForgeRegistryTable apoli$table;

    @Unique
    private Map<ResourceLocation, Holder.Reference<T>> apoli$retired;

    @Override
    public void apoli$attach(ForgeRegistryTable table) {
        this.apoli$table = table;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void apoli$alias(ResourceLocation alias, ResourceLocation target) {
        Registry<T> self = (Registry<T>) (Object) this;
        Holder.Reference<T> reference = this.holdersByName.get(target);
        if (reference == null) {
            reference = Holder.Reference.createStandAlone(self.holderOwner(), ResourceKey.create(self.key(), target));
            this.holdersByName.put(target, reference);
        }
        this.holdersByName.put(alias, reference);
        this.apoli$table.apoli$alias(alias, target);
    }

    @Override
    public void apoli$unregisterCustom(Set<ResourceLocation> keep) {
        apoli$retire(value -> value instanceof CustomMobEffect effect && !keep.contains(effect.id));
    }

    @Override
    public void apoli$unregisterData(Set<ResourceLocation> keep) {
        apoli$retire(value -> value instanceof DataEnchantment enchantment && !keep.contains(enchantment.id));
    }

    @Override
    public CustomMobEffect apoli$register(CustomMobEffect effect) {
        CustomMobEffect installed = effect;
        if (apoli$recall(effect.id) instanceof CustomMobEffect earlier) {
            earlier.copyFrom(effect);
            installed = earlier;
        }
        this.apoli$table.apoli$add(effect.id, installed);
        return installed;
    }

    @Override
    public DataEnchantment apoli$registerData(DataEnchantment enchantment) {
        DataEnchantment installed = apoli$recall(enchantment.id) instanceof DataEnchantment earlier ? earlier : enchantment;
        this.apoli$table.apoli$add(enchantment.id, installed);
        return installed;
    }

    @Override
    public boolean apoli$placeAt(CustomMobEffect effect, int id) {
        return apoli$moveTo(effect, id);
    }

    @Override
    public boolean apoli$placeDataAt(DataEnchantment enchantment, int id) {
        return apoli$moveTo(enchantment, id);
    }

    @Unique
    private void apoli$retire(Predicate<Object> retires) {
        this.apoli$table.apoli$retire(retires);
        Iterator<Map.Entry<ResourceLocation, Holder.Reference<T>>> entries = this.holdersByName.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<ResourceLocation, Holder.Reference<T>> entry = entries.next();
            if (!apoli$retires(entry.getValue(), retires)) continue;
            if (this.apoli$retired == null) this.apoli$retired = new HashMap<>();
            this.apoli$retired.put(entry.getKey(), entry.getValue());
            entries.remove();
        }
        this.holders.keySet().removeIf(retires);
        this.holdersById.replaceAll(reference -> apoli$retires(reference, retires) ? null : reference);
        this.holdersSorted = null;
    }

    @Unique
    private @Nullable Object apoli$recall(ResourceLocation id) {
        Holder.Reference<T> reference = this.apoli$retired == null ? null : this.apoli$retired.remove(id);
        if (reference == null) return null;
        this.holdersByName.put(id, reference);
        return reference.isBound() ? reference.value() : null;
    }

    @Unique
    private boolean apoli$moveTo(Object value, int id) {
        int current = this.apoli$table.apoli$idOf(value);
        if (!this.apoli$table.apoli$moveTo(value, id)) return false;
        if (current == id) return true;
        if (this.holdersById.size() <= id) this.holdersById.size(id + 1);
        Holder.Reference<T> moving = this.holdersById.get(current);
        this.holdersById.set(current, this.holdersById.get(id));
        this.holdersById.set(id, moving);
        this.holdersSorted = null;
        return true;
    }

    @Unique
    private static boolean apoli$retires(@Nullable Holder.Reference<?> reference, Predicate<Object> retires) {
        return reference != null && reference.isBound() && retires.test(reference.value());
    }
}
