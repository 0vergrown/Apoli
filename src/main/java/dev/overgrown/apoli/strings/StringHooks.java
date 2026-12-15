package dev.overgrown.apoli.strings;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class StringHooks {
    private StringHooks() {}

    public static void register() {
        StringChat.register();
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, event -> StringExpression.clearCaches());
        if (FMLEnvironment.dist.isClient()) dev.overgrown.apoli.strings.client.ClientGuiStrings.registerEvents();
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> resync(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> resync(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, event -> resync(event.getEntity()));
    }

    private static void resync(Player player) {
        if (player instanceof ServerPlayer serverPlayer) StringResourcePower.resync(serverPlayer);
    }

    public static void registerPayloads(PayloadRegistrar registrar) {
        registrar.playToClient(GuiStringsPayload.TYPE, GuiStringsPayload.CODEC, (payload, ctx) -> {
            if (FMLEnvironment.dist.isClient()) ctx.enqueueWork(() -> dev.overgrown.apoli.strings.client.ClientGuiStrings.receive(payload));
        });
    }
}
