package dev.overgrown.apoli.enchantment;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class EnchantmentNetworking {
    private static final int MAX_JSON = 1 << 20;
    private static final Set<UUID> PENDING_JOIN = new HashSet<>();

    private EnchantmentNetworking() {}

    public record ClientEnchantmentData(ResourceLocation id, int networkId, String json) {
        public ClientEnchantmentData(FriendlyByteBuf buf) {
            this(buf.readResourceLocation(), buf.readVarInt(), buf.readUtf(MAX_JSON));
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeResourceLocation(id);
            buf.writeVarInt(networkId);
            buf.writeUtf(json, MAX_JSON);
        }
    }

    public record SyncEnchantmentsPacket(List<ClientEnchantmentData> enchantments) implements FabricPacket {
        public static final ResourceLocation CHANNEL = Apoli.id("enchantments");
        public static final PacketType<SyncEnchantmentsPacket> TYPE = PacketType.create(CHANNEL, SyncEnchantmentsPacket::new);

        public SyncEnchantmentsPacket(FriendlyByteBuf buf) {
            this(buf.readList(ClientEnchantmentData::new));
        }

        static SyncEnchantmentsPacket of(List<EnchantmentRuntime.Definition> definitions) {
            List<ClientEnchantmentData> data = new ArrayList<>(definitions.size());
            for (EnchantmentRuntime.Definition definition : definitions) {
                Enchantment enchantment = BuiltInRegistries.ENCHANTMENT.get(definition.id());
                int networkId = enchantment instanceof DataEnchantment ? BuiltInRegistries.ENCHANTMENT.getId(enchantment) : -1;
                data.add(new ClientEnchantmentData(definition.id(), networkId, EnchantmentRuntime.clientJson(definition.json()).toString()));
            }
            return new SyncEnchantmentsPacket(List.copyOf(data));
        }

        @Override
        public void write(FriendlyByteBuf buf) {
            buf.writeCollection(enchantments, (b, e) -> e.write(b));
        }

        @Override
        public PacketType<?> getType() {
            return TYPE;
        }
    }

    public static void sync(ServerPlayer player, boolean isSinglePlayer) {
        if (isSinglePlayer || !ServerPlayNetworking.canSend(player, SyncEnchantmentsPacket.CHANNEL)) return;
        ServerPlayNetworking.send(player, EnchantmentRuntime.payload());
    }

    public static void syncOnJoin(ServerPlayer player, boolean isSinglePlayer) {
        if (isSinglePlayer) return;
        if (ServerPlayNetworking.canSend(player, SyncEnchantmentsPacket.CHANNEL)) {
            ServerPlayNetworking.send(player, EnchantmentRuntime.payload());
        } else {
            PENDING_JOIN.add(player.getUUID());
        }
    }

    public static void syncIfPending(ServerPlayer player, boolean isSinglePlayer) {
        if (!PENDING_JOIN.remove(player.getUUID())) return;
        sync(player, isSinglePlayer);
    }

    public static void forget(UUID player) {
        PENDING_JOIN.remove(player);
    }
}
