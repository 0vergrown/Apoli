package dev.overgrown.apoli.strings;

import dev.overgrown.apoli.Apoli;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

public final class StringHooks {
    private StringHooks() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(GuiStringsPayload.TYPE, GuiStringsPayload.CODEC);
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return Apoli.id("string_expressions");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                StringExpression.clearCaches();
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> resync(handler.getPlayer()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> resync(newPlayer));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> resync(player));
    }

    private static void resync(ServerPlayer player) {
        StringResourcePower.resync(player);
    }
}
