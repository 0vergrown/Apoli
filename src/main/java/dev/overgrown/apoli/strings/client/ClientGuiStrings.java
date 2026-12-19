package dev.overgrown.apoli.strings.client;

import dev.overgrown.apoli.strings.StrFill;
import dev.overgrown.apoli.strings.StrInterp;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

@Environment(EnvType.CLIENT)
public final class ClientGuiStrings {
    private static final int MEMO_LIMIT = 256;
    private static final Map<String, Component> VALUES = new HashMap<>();
    private static final Map<Component, Component> MEMO = new IdentityHashMap<>();
    private static final Map<Component, Component> TICK_MEMO = new IdentityHashMap<>();
    private static int containerId = -1;
    private static boolean filledHere;

    private ClientGuiStrings() {}

    public static void registerEvents() {
        StrFill.setViewer(ViewerStrings::fill);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientGuiStrings::clear));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ViewerStrings.clear();
            TICK_MEMO.clear();
        });
    }

    private static void clear() {
        VALUES.clear();
        MEMO.clear();
        TICK_MEMO.clear();
        ViewerStrings.clear();
        containerId = -1;
    }

    public static void receive(int menuId, Map<String, Component> values) {
        if (menuId != containerId) {
            VALUES.clear();
            containerId = menuId;
        }
        VALUES.putAll(values);
        MEMO.clear();
        TICK_MEMO.clear();
    }

    public static Component substitute(Component text, int menuId) {
        if (!StrInterp.hasTemplate(text)) return text;
        Component hit = MEMO.get(text);
        if (hit == null) hit = TICK_MEMO.get(text);
        if (hit != null) return hit;
        boolean current = menuId == containerId;
        filledHere = false;
        Component out = StrInterp.rewrite(text, source -> {
            Component sent = current ? VALUES.get(source) : null;
            if (sent != null) return sent;
            filledHere = true;
            return ViewerStrings.value(source);
        });
        Map<Component, Component> memo = filledHere ? TICK_MEMO : MEMO;
        if (memo.size() >= MEMO_LIMIT) memo.clear();
        memo.put(text, out);
        return out;
    }
}
