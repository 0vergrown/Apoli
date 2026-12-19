package dev.overgrown.apoli.mixin.enchantment;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.overgrown.apoli.enchantment.EnchantmentAliases;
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
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.Optional;

@Mixin(MappedRegistry.class)
public abstract class EnchantmentRegistryAliasMixin<T> {
    @Final
    @Shadow
    private ResourceKey<? extends Registry<T>> key;
    @Final
    @Shadow
    private Map<ResourceLocation, Holder.Reference<T>> byLocation;

    @Unique
    @Nullable
    private Holder.Reference<T> apoli$alias(@Nullable ResourceLocation id) {
        if (id == null || !Registries.ENCHANTMENT.equals(this.key)) return null;
        ResourceLocation target = EnchantmentAliases.target(id);
        return target == null ? null : this.byLocation.get(target);
    }

    @ModifyReturnValue(method = "get(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;", at = @At("RETURN"))
    private T apoli$aliasByLocation(T original, @Local(argsOnly = true) @Nullable ResourceLocation id) {
        if (original != null) return original;
        Holder.Reference<T> alias = this.apoli$alias(id);
        return alias == null ? null : alias.value();
    }

    @ModifyReturnValue(method = "get(Lnet/minecraft/resources/ResourceKey;)Ljava/lang/Object;", at = @At("RETURN"))
    private T apoli$aliasByKey(T original, @Local(argsOnly = true) @Nullable ResourceKey<T> resourceKey) {
        if (original != null || resourceKey == null) return original;
        Holder.Reference<T> alias = this.apoli$alias(resourceKey.location());
        return alias == null ? null : alias.value();
    }

    @ModifyReturnValue(method = "getHolder(Lnet/minecraft/resources/ResourceKey;)Ljava/util/Optional;", at = @At("RETURN"))
    private Optional<Holder.Reference<T>> apoli$aliasHolder(Optional<Holder.Reference<T>> original, @Local(argsOnly = true) ResourceKey<T> resourceKey) {
        if (original.isPresent()) return original;
        Holder.Reference<T> alias = this.apoli$alias(resourceKey.location());
        return alias == null ? original : Optional.of(alias);
    }
}
