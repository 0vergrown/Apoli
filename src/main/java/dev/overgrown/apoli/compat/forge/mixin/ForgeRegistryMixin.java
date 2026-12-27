package dev.overgrown.apoli.compat.forge.mixin;

import com.google.common.collect.BiMap;
import dev.overgrown.apoli.compat.forge.ForgeRegistryTable;
import dev.overgrown.apoli.compat.forge.ForgeRegistryWrapper;
import dev.overgrown.apoli.effects.CustomMobEffect;
import dev.overgrown.apoli.enchantment.DataEnchantment;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.BitSet;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

@Mixin(targets = "net.minecraftforge.registries.ForgeRegistry", remap = false)
public abstract class ForgeRegistryMixin<V> implements ForgeRegistryTable {
    @Unique
    private static final int apoli$MAX_GAP = 4096;

    @Shadow
    @Final
    private BiMap<Integer, V> ids;
    @Shadow
    @Final
    private BiMap<ResourceLocation, V> names;
    @Shadow
    @Final
    private BiMap<ResourceKey<V>, V> keys;
    @Shadow
    @Final
    private Map<ResourceLocation, ResourceLocation> aliases;
    @Shadow
    @Final
    Map<ResourceLocation, ?> slaves;
    @Shadow
    @Final
    private BitSet availabilityMap;
    @Shadow
    @Final
    private Map<ResourceLocation, Holder.Reference<V>> delegatesByName;
    @Shadow
    @Final
    private Map<V, Holder.Reference<V>> delegatesByValue;
    @Shadow
    @Final
    private BiMap<?, V> owners;
    @Shadow
    boolean isFrozen;

    @Shadow
    abstract int add(int id, ResourceLocation key, V value, String owner);

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void apoli$attachWrapper(CallbackInfo ci) {
        for (Object slave : this.slaves.values()) {
            if (slave instanceof ForgeRegistryWrapper wrapper) wrapper.apoli$attach(this);
        }
    }

    @ModifyArg(method = "makeSnapshot", at = @At(value = "INVOKE",
        target = "Lcom/google/common/collect/BiMap;forEach(Ljava/util/function/BiConsumer;)V", remap = false), remap = false)
    private BiConsumer<Integer, V> apoli$skipRuntimeEntries(BiConsumer<Integer, V> consumer) {
        return (id, value) -> {
            if (!(value instanceof CustomMobEffect) && !(value instanceof DataEnchantment)) consumer.accept(id, value);
        };
    }

    @Override
    @SuppressWarnings("unchecked")
    public void apoli$add(ResourceLocation id, Object value) {
        boolean frozen = this.isFrozen;
        this.isFrozen = false;
        try {
            add(this.availabilityMap.length(), id, (V) value, id.getNamespace());
        } finally {
            this.isFrozen = frozen;
        }
    }

    @Override
    public void apoli$retire(Predicate<Object> retires) {
        this.ids.entrySet().removeIf(entry -> {
            if (!retires.test(entry.getValue())) return false;
            this.availabilityMap.clear(entry.getKey());
            return true;
        });
        this.names.values().removeIf(retires);
        this.keys.values().removeIf(retires);
        this.owners.values().removeIf(retires);
        this.delegatesByValue.keySet().removeIf(retires);
        this.delegatesByName.values().removeIf(delegate -> delegate.isBound() && retires.test(delegate.value()));
    }

    @Override
    public int apoli$idOf(Object value) {
        Integer id = this.ids.inverse().get(value);
        return id == null ? -1 : id;
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean apoli$moveTo(Object value, int id) {
        int current = apoli$idOf(value);
        if (current < 0 || id < 0 || id > this.availabilityMap.length() + apoli$MAX_GAP) return false;
        if (current == id) return true;
        this.ids.remove(current);
        V displaced = this.ids.remove(id);
        this.ids.put(id, (V) value);
        this.availabilityMap.set(id);
        if (displaced == null) this.availabilityMap.clear(current);
        else this.ids.put(current, displaced);
        return true;
    }

    @Override
    public void apoli$alias(ResourceLocation alias, ResourceLocation target) {
        this.aliases.put(alias, target);
    }
}
