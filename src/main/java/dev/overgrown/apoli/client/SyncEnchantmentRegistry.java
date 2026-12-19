package dev.overgrown.apoli.client;

import dev.overgrown.apoli.Apoli;
import dev.overgrown.apoli.enchantment.EnchantmentNetworking;
import dev.overgrown.apoli.enchantment.EnchantmentRuntime;
import dev.overgrown.apoli.mixin.enchantment.CreativeModeTabsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.CreativeModeTab;

public final class SyncEnchantmentRegistry {
    private SyncEnchantmentRegistry() {}

    public static void sync(Minecraft client, ClientPacketListener listener, FriendlyByteBuf buf) {
        EnchantmentNetworking.SyncEnchantmentsPacket packet = new EnchantmentNetworking.SyncEnchantmentsPacket(buf);
        client.execute(() -> {
            try {
                EnchantmentRuntime.installFromServer(packet.enchantments(), listener.registryAccess());
                EnchantmentClientTags.rebind();
                CreativeModeTab.ItemDisplayParameters parameters = CreativeModeTabsAccessor.apoli$getCachedParameters();
                if (parameters != null) CreativeModeTabsAccessor.apoli$buildAllTabContents(parameters);
            } catch (RuntimeException e) {
                Apoli.LOGGER.error("[Apoli] Could not apply the server's enchantments", e);
            }
        });
    }

    public static void disconnect(Minecraft client) {
        EnchantmentClientTags.clear();
        if (client.getSingleplayerServer() == null) EnchantmentRuntime.clear();
    }
}
