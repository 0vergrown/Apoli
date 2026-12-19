package dev.overgrown.apoli.client;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EnchantmentClientTags {
    @Nullable
    private static TagNetworkSerialization.NetworkPayload payload;

    private EnchantmentClientTags() {}

    public static void capture(@Nullable TagNetworkSerialization.NetworkPayload received) {
        if (received != null) payload = received;
    }

    public static void rebind() {
        TagNetworkSerialization.NetworkPayload current = payload;
        if (current == null) return;
        Map<TagKey<Enchantment>, List<Holder<Enchantment>>> tags = new HashMap<>();
        TagNetworkSerialization.deserializeTagsFromNetwork(Registries.ENCHANTMENT, BuiltInRegistries.ENCHANTMENT, current, tags::put);
        BuiltInRegistries.ENCHANTMENT.bindTags(tags);
    }

    public static void clear() {
        payload = null;
    }
}
