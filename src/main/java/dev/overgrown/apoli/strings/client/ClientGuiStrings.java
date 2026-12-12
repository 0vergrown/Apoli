package dev.overgrown.apoli.strings.client;

import dev.overgrown.apoli.strings.GuiStringsPayload;
import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.strings.StrInterp;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

@Environment(EnvType.CLIENT)
public final class ClientGuiStrings {
    private static final int MEMO_LIMIT = 256;
    private static final Map<String, Component> VALUES = new HashMap<>();
    private static final Map<Component, Component> MEMO = new IdentityHashMap<>();
    private static int containerId = -1;

    private ClientGuiStrings() {}

    public static void registerEvents() {
        StrFill.setViewer(ViewerStrings::fill);
        ClientPlayNetworking.registerGlobalReceiver(GuiStringsPayload.TYPE, (payload, context) -> receive(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientGuiStrings::clear));
        ClientTickEvents.END_CLIENT_TICK.register(client -> ViewerStrings.clear());
    }

    private static void clear() {
        VALUES.clear();
        MEMO.clear();
        ViewerStrings.clear();
        containerId = -1;
    }

    public static void receive(GuiStringsPayload payload) {
        if (payload.containerId() != containerId) {
            VALUES.clear();
            containerId = payload.containerId();
        }
        VALUES.putAll(payload.values());
        MEMO.clear();
    }

    public static Component substitute(Component text, int menuId) {
        if (!StrInterp.hasTemplate(text)) return text;
        Component hit = MEMO.get(text);
        if (hit != null) return hit;
        boolean current = menuId == containerId;
        Component out = StrInterp.rewrite(text, source -> current ? VALUES.getOrDefault(source, Component.empty()) : Component.empty());
        if (MEMO.size() >= MEMO_LIMIT) MEMO.clear();
        MEMO.put(text, out);
        return out;
    }
}
